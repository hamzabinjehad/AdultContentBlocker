package app.hisn.core;

import java.io.IOException;
import java.security.SecureRandom;

/** Applies policy before forwarding a DNS message. No queries or answers are retained. */
public final class DnsExchange {
    public static final class Resolution {
        public final byte[] answer;
        public final boolean blocked;
        public final boolean rewrite;
        /** Offset just past the validated question, so the caller can read the client's
         * EDNS ceiling without parsing and evaluating the same query a second time. */
        public final int questionEnd;
        Resolution(byte[] answer, boolean blocked, int questionEnd) {
            this(answer, blocked, false, questionEnd);
        }
        Resolution(byte[] answer, boolean blocked, boolean rewrite, int questionEnd) {
            this.answer = answer;
            this.blocked = blocked;
            this.rewrite = rewrite;
            this.questionEnd = questionEnd;
        }
    }
    public interface Transport {
        byte[] exchange(byte[] query) throws IOException;
    }

    /** One validated request. Local answers are available before any transport is scheduled. */
    public static final class PreparedQuery {
        private final DnsExchange owner;
        private final DnsPolicy.Question question;
        private final DnsPolicy.Result result;

        private PreparedQuery(DnsExchange owner, DnsPolicy.Question question, DnsPolicy.Result result) {
            this.owner = owner;
            this.question = question;
            this.result = result;
        }

        public Resolution localAnswer() {
            return result.action == DnsPolicy.Action.FORWARD || needsTargetAddresses(question, result)
                    ? null : local(result);
        }

        /** Preserves only the already validated question and optional OPT. */
        public byte[] failureAnswer() {
            return DnsPolicy.response(question.wire, question.end, 2);
        }

        /** Preserves the question and asks the UDP client to retry over TCP. */
        public byte[] truncatedAnswer() {
            return DnsPolicy.truncated(question.wire, question.end);
        }

        public int udpResponseLimit() {
            return owner.policy.udpResponseLimit(question.wire, question.end);
        }
    }

    private final DnsPolicy policy;
    private final Transport transport;
    private final SecureRandom random = new SecureRandom();

    public DnsExchange(DnsPolicy policy, Transport transport) {
        if (policy == null || transport == null) throw new IllegalArgumentException("Missing dependency");
        this.policy = policy;
        this.transport = transport;
    }

    public byte[] resolve(byte[] query) throws IOException {
        return resolveDetailed(query).answer;
    }

    public Resolution resolveDetailed(byte[] query) throws IOException {
        PreparedQuery prepared = prepare(query);
        return resolve(prepared.question, prepared.result);
    }

    public PreparedQuery prepare(byte[] query) throws IOException {
        if (query == null) throw new IOException("Missing DNS request");
        if (query.length < 17 || query.length > 4096) throw new IOException("Unsupported DNS request");
        DnsPolicy.Question question = DnsPolicy.parse(query.clone());
        return new PreparedQuery(this, question, supportedResult(question));
    }

    /**
     * An allowed query may have waited for a resolver worker. Apply current rules again
     * before sending it upstream, using the same validated wire and question.
     */
    public Resolution resolvePrepared(PreparedQuery prepared) throws IOException {
        if (prepared == null || prepared.owner != this) {
            throw new IllegalArgumentException("DNS request belongs to a different exchange");
        }
        DnsPolicy.Question question = prepared.question;
        DnsPolicy.Result result = prepared.result;
        if (result.action == DnsPolicy.Action.FORWARD || needsTargetAddresses(question, result)) {
            result = supportedResult(question);
        }
        return resolve(question, result);
    }

    private DnsPolicy.Result supportedResult(DnsPolicy.Question question) throws IOException {
        DnsPolicy.Result result = policy.evaluateQuestion(question);
        if (result.action == DnsPolicy.Action.UNSUPPORTED) throw new IOException("Unsupported DNS request");
        return result;
    }

    private static Resolution local(DnsPolicy.Result result) {
        return new Resolution(result.response, result.action == DnsPolicy.Action.BLOCK,
                result.action == DnsPolicy.Action.REWRITE, result.questionEnd);
    }

    /** A SafeSearch alias answers an address question only together with the target's addresses.
     * Android's resolver does not ask again for an alias that arrives alone: it reports the name
     * as not found, and the search engine does not open at all. */
    private static boolean needsTargetAddresses(DnsPolicy.Question question, DnsPolicy.Result result) {
        return result.action == DnsPolicy.Action.REWRITE && question != null
                && (question.type == 1 || question.type == 28);
    }

    /** Most addresses copied into one alias answer; keeps the reply inside a plain UDP message. */
    private static final int MAX_TARGET_ADDRESSES = 8;
    private static final int ALIAS_TTL = 300;

    /**
     * Ask the resolver for the alias target's addresses and return the alias followed by them.
     * Only the target's name is sent upstream, never the name that was asked for, so the
     * unrestricted addresses are not fetched at all.
     */
    private Resolution resolveAlias(DnsPolicy.Question question, DnsPolicy.Result result) throws IOException {
        byte[] target = DnsPolicy.encodeName(result.rewriteTarget);
        byte[] outbound = new byte[12 + target.length + 4];
        int upstreamId = random.nextInt(65536);
        outbound[0] = (byte) (upstreamId >>> 8);
        outbound[1] = (byte) upstreamId;
        outbound[2] = 0x01; // recursion desired
        outbound[5] = 1;    // one question
        System.arraycopy(target, 0, outbound, 12, target.length);
        int at = 12 + target.length;
        outbound[at++] = (byte) (question.type >>> 8);
        outbound[at++] = (byte) question.type;
        outbound[at++] = 0;
        outbound[at] = 1;   // IN
        int targetQuestionEnd = outbound.length;
        byte[] response = transport.exchange(outbound.clone());
        if (response == null || response.length < targetQuestionEnd || response.length > 4096
                || response[0] != outbound[0] || response[1] != outbound[1]
                || (response[2] & 0xf8) != 0x80 || (response[2] & 2) != 0
                || response[4] != 0 || response[5] != 1) {
            throw new IOException("Invalid or truncated DNS reply");
        }
        for (int i = 12; i < targetQuestionEnd; i++) {
            if (response[i] != outbound[i]) throw new IOException("DNS question mismatch");
        }
        int code = response[3] & 0x0f;
        if (code != 0 && code != 3) throw new IOException("Resolver failed for the alias target");
        if (policy.blocksReply(response)) {
            return new Resolution(DnsPolicy.response(question.wire, question.end, 3), true, result.questionEnd);
        }
        // The alias record the policy built: its target name starts 12 bytes after the question.
        byte[] alias = result.response;
        int targetOffset = question.end + 12;
        int addressLength = question.type == 1 ? 4 : 16;
        java.io.ByteArrayOutputStream answer = new java.io.ByteArrayOutputStream(alias.length + 128);
        answer.write(alias, 0, alias.length);
        int answers = 1, cursor = targetQuestionEnd, records = ((response[6] & 0xff) << 8) | (response[7] & 0xff);
        for (int record = 0; record < records && answers <= MAX_TARGET_ADDRESSES; record++) {
            cursor = skipName(response, cursor);
            if (cursor + 10 > response.length) throw new IOException("Malformed DNS reply");
            int type = ((response[cursor] & 0xff) << 8) | (response[cursor + 1] & 0xff);
            int dnsClass = ((response[cursor + 2] & 0xff) << 8) | (response[cursor + 3] & 0xff);
            int length = ((response[cursor + 8] & 0xff) << 8) | (response[cursor + 9] & 0xff);
            int data = cursor + 10;
            if (data + length > response.length) throw new IOException("Malformed DNS reply");
            if (type == question.type && dnsClass == 1 && length == addressLength) {
                answer.write(0xc0 | (targetOffset >>> 8));
                answer.write(targetOffset);
                answer.write(0); answer.write(type);
                answer.write(0); answer.write(1);
                // Never outlive the alias, whatever lifetime the resolver reports.
                long ttl = ((response[cursor + 4] & 0xffL) << 24) | ((response[cursor + 5] & 0xffL) << 16)
                        | ((response[cursor + 6] & 0xffL) << 8) | (response[cursor + 7] & 0xffL);
                int kept = (int) Math.min(ttl, ALIAS_TTL);
                answer.write(kept >>> 24); answer.write(kept >>> 16); answer.write(kept >>> 8); answer.write(kept);
                answer.write(0); answer.write(length);
                answer.write(response, data, length);
                answers++;
            }
            cursor = data + length;
        }
        byte[] wire = answer.toByteArray();
        wire[6] = 0;
        wire[7] = (byte) answers;
        return new Resolution(wire, false, true, result.questionEnd);
    }

    /** The offset just past one (possibly compressed) name. */
    private static int skipName(byte[] message, int offset) throws IOException {
        while (true) {
            if (offset >= message.length) throw new IOException("Malformed DNS reply");
            int size = message[offset] & 0xff;
            if (size == 0) return offset + 1;
            if ((size & 0xc0) == 0xc0) {
                if (offset + 2 > message.length) throw new IOException("Malformed DNS reply");
                return offset + 2;
            }
            if (size > 63) throw new IOException("Malformed DNS reply");
            offset += size + 1;
        }
    }

    private Resolution resolve(DnsPolicy.Question question, DnsPolicy.Result result) throws IOException {
        if (needsTargetAddresses(question, result)) return resolveAlias(question, result);
        if (result.action != DnsPolicy.Action.FORWARD) return local(result);
        byte[] request = question.wire;
        byte[] outbound = request.clone();
        int upstreamId = random.nextInt(65536);
        byte high = (byte) (upstreamId >>> 8), low = (byte) upstreamId;
        outbound[0] = high;
        outbound[1] = low;
        // The transport sees its own buffer. Validate against the original question and ID.
        byte[] response = transport.exchange(outbound);
        if (response == null || response.length < result.questionEnd || response.length > 4096
                || response[0] != high || response[1] != low
                || (response[2] & 0xf8) != 0x80 || (response[2] & 2) != 0
                || response[4] != 0 || response[5] != 1) {
            throw new IOException("Invalid or truncated DNS reply");
        }
        for (int i = 12; i < result.questionEnd; i++) {
            if (response[i] != request[i]) throw new IOException("DNS question mismatch");
        }
        if (policy.blocksReply(response))
            return new Resolution(DnsPolicy.response(request, question.end, 3), true, result.questionEnd);
        byte[] answer = response.clone();
        answer[0] = request[0];
        answer[1] = request[1];
        return new Resolution(answer, false, result.questionEnd);
    }
}
