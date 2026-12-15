package app.hisn.core;

import java.util.Arrays;

/** Offline DNS decision prototype. It does not open sockets or route packets. */
public final class DnsPolicy {
    public interface Rules { DomainPolicy.Decision evaluate(String hostname); }
    /** Returns a CNAME target, or null to forward normally. */
    public interface Rewriter { String target(String hostname); }
    public enum Action { BLOCK, FORWARD, REWRITE, UNSUPPORTED }
    private static final Result UNSUPPORTED = new Result(Action.UNSUPPORTED, null, 0);

    public static final class Result {
        public final Action action;
        /** Only present for a BLOCK decision. */
        public final byte[] response;
        /** Only present for a REWRITE decision. */
        public final String rewriteTarget;
        final int questionEnd;
        private Result(Action action, byte[] response, int questionEnd) {
            this(action, response, questionEnd, null);
        }
        private Result(Action action, byte[] response, int questionEnd, String rewriteTarget) {
            this.action = action;
            this.response = response;
            this.questionEnd = questionEnd;
            this.rewriteTarget = rewriteTarget;
        }
    }

    private final Rules domains;
    private final Rewriter rewriter;

    /** A structurally validated question; its wire buffer belongs to the caller. */
    static final class Question {
        final byte[] wire;
        final String name;
        final int type;
        final int end;

        Question(byte[] wire, String name, int type, int end) {
            this.wire = wire;
            this.name = name;
            this.type = type;
            this.end = end;
        }
    }

    public DnsPolicy(DomainPolicy domains) {
        this(domains == null ? null : domains::evaluate);
    }

    public DnsPolicy(Rules domains) {
        this(domains, null);
    }

    public DnsPolicy(Rules domains, Rewriter rewriter) {
        if (domains == null) throw new IllegalArgumentException("Missing domain policy");
        this.domains = domains;
        this.rewriter = rewriter;
    }

    /** Handles one uncompressed, standard, single-question IN query with an optional EDNS(0) OPT.
     * Anything else is explicitly unsupported, not treated as safe or blocked. */
    public Result evaluate(byte[] query) {
        return evaluateQuestion(parse(query));
    }

    static Question parse(byte[] query) {
        if (query == null || query.length < 17 || query.length > 4096) return null;
        int flags = read16(query, 2);
        int additional = read16(query, 10);
        if ((flags & ~0x0130) != 0 || read16(query, 4) != 1 || read16(query, 6) != 0
                || read16(query, 8) != 0 || additional > 1) return null;
        int offset = 12;
        StringBuilder name = new StringBuilder(Math.min(query.length - 17, 64));
        int wireLength = 1;
        while (true) {
            if (offset >= query.length) return null;
            int size = query[offset++] & 0xff;
            if (size == 0) break;
            if (size > 63 || offset + size > query.length) return null;
            wireLength += size + 1;
            if (wireLength > 255) return null;
            if (name.length() > 0) name.append('.');
            for (int i = 0; i < size; i++) {
                int b = query[offset++] & 0xff;
                if (b < 33 || b > 126 || b == '.') return null;
                name.append((char) b);
            }
        }
        if (offset + 4 > query.length || read16(query, offset + 2) != 1) return null;
        int queryType = read16(query, offset);
        int questionEnd = offset + 4;
        if (additional == 0) {
            if (questionEnd != query.length || query.length > 512) return null;
        } else if (!validOpt(query, questionEnd)) {
            return null;
        }
        return new Question(query, name.toString(), queryType, questionEnd);
    }

    Result evaluateQuestion(Question question) {
        if (question == null) return UNSUPPORTED;
        DomainPolicy.Decision decision = decide(question.name);
        if (decision == DomainPolicy.Decision.INVALID) return UNSUPPORTED;
        if (decision == DomainPolicy.Decision.ALLOW) {
            // HTTPS/SVCB can carry endpoint IP hints used before A/AAAA answers.
            // Return the same restricted CNAME so those hints cannot bypass SafeSearch.
            if (rewriter != null && (question.type == 1 || question.type == 28
                    || question.type == 64 || question.type == 65)) {
                String rewrite = rewriter.target(question.name);
                if (rewrite != null) {
                    return new Result(Action.REWRITE, cnameResponse(question.wire, question.end, rewrite),
                            question.end, rewrite);
                }
            }
            return new Result(Action.FORWARD, null, question.end);
        }
        return new Result(Action.BLOCK, response(question.wire, question.end, 3), question.end);
    }

    /** A supported query whose resolver failed receives SERVFAIL, never an unfiltered fallback. */
    public byte[] failureResponse(byte[] query) {
        Result parsed = evaluate(query);
        return parsed.action == Action.UNSUPPORTED ? null : response(query, parsed.questionEnd, 2);
    }

    public byte[] blockedResponse(byte[] query) {
        Result parsed = evaluate(query);
        return parsed.action == Action.UNSUPPORTED ? null : response(query, parsed.questionEnd, 3);
    }

    /** Preserve only a validated question/OPT and request a TCP retry, never cut record bytes. */
    public byte[] truncatedResponse(byte[] query) {
        Result parsed = evaluate(query);
        if (parsed.action == Action.UNSUPPORTED) return null;
        return truncated(query, parsed.questionEnd);
    }

    static byte[] truncated(byte[] query, int questionEnd) {
        byte[] truncated = response(query, questionEnd, 0);
        truncated[2] |= 2;
        return truncated;
    }

    /** Client-advertised UDP ceiling, capped below the unfragmented tunnel MTU. */
    public int udpResponseLimit(byte[] query) {
        Result parsed = evaluate(query);
        if (parsed.action == Action.UNSUPPORTED) return 0;
        return udpResponseLimit(query, parsed.questionEnd);
    }

    /**
     * The same ceiling for a query already parsed by {@link #evaluate} (or by
     * {@link DnsExchange}), avoiding a second full policy evaluation per answer.
     * Returns 0 for an offset that cannot belong to this supported query.
     */
    public int udpResponseLimit(byte[] query, int questionEnd) {
        if (query == null || questionEnd < 17 || questionEnd > query.length) return 0;
        if (read16(query, 10) == 0) return 512;
        if (questionEnd + 11 > query.length) return 0;
        return Math.max(512, Math.min(1232, read16(query, questionEnd + 3)));
    }

    // Alias targets get the same underscore/single-label handling as questions.
    boolean blocksReply(byte[] reply) throws java.io.IOException { return DnsReplyGuard.blocks(reply, this::decide); }

    private DomainPolicy.Decision decide(String name) {
        DomainPolicy.Decision decision = domains.evaluate(name);
        return decision == DomainPolicy.Decision.INVALID ? nonHostname(name) : decision;
    }

    /** No domain rule can equal a root, single-label or underscore (SRV, DKIM, DDR) name, so
     * those are forwarded. The hostname after the last underscore label is still checked:
     * _sip._tcp.blocked.example stays blocked. A malformed suffix remains unsupported. */
    private DomainPolicy.Decision nonHostname(String name) {
        int underscore = name.lastIndexOf('_');
        if (underscore < 0) return name.indexOf('.') < 0 ? DomainPolicy.Decision.ALLOW : DomainPolicy.Decision.INVALID;
        int dot = name.indexOf('.', underscore);
        if (dot < 0 || name.indexOf('.', dot + 1) < 0) return DomainPolicy.Decision.ALLOW;
        return domains.evaluate(name.substring(dot + 1));
    }

    /** A CNAME answer with the question intact and no upstream records. For an address
     * question {@link DnsExchange} appends the target's addresses before it is sent. */
    private static byte[] cnameResponse(byte[] query, int questionEnd, String target) {
        byte[] wire = encodeName(target);
        byte[] response = new byte[questionEnd + 12 + wire.length];
        System.arraycopy(query, 0, response, 0, questionEnd);
        int flags = 0x8000 | 0x0080 | (read16(query, 2) & 0x0100);
        response[2] = (byte) (flags >>> 8);
        response[3] = (byte) flags;
        response[6] = 0; response[7] = 1;   // one answer
        response[8] = 0; response[9] = 0;   // no authority
        response[10] = 0; response[11] = 0; // no additional (the OPT record is dropped)
        int at = questionEnd;
        response[at++] = (byte) 0xc0; response[at++] = 0x0c; // name points at the question
        response[at++] = 0; response[at++] = 5;              // CNAME
        response[at++] = 0; response[at++] = 1;              // IN
        response[at++] = 0; response[at++] = 0; response[at++] = 1; response[at++] = 0x2c; // TTL 300
        response[at++] = (byte) (wire.length >>> 8);
        response[at++] = (byte) wire.length;
        System.arraycopy(wire, 0, response, at, wire.length);
        return response;
    }

    static byte[] encodeName(String target) {
        if (target == null || target.isEmpty() || target.length() > 253) {
            throw new IllegalArgumentException("Invalid rewrite target");
        }
        byte[] out = new byte[target.length() + 2];
        int at = 0;
        for (String label : target.split("\\.", -1)) {
            if (label.isEmpty() || label.length() > 63) throw new IllegalArgumentException("Invalid label");
            out[at++] = (byte) label.length();
            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);
                if (c < 33 || c > 126 || c == '.') throw new IllegalArgumentException("Invalid label");
                out[at++] = (byte) c;
            }
        }
        out[at++] = 0;
        return java.util.Arrays.copyOf(out, at);
    }

    static byte[] response(byte[] query, int questionEnd, int code) {
        int additional = read16(query, 10);
        int flags = read16(query, 2);
        // Do not echo client cookies, padding, or other request-only OPT options.
        byte[] response = Arrays.copyOf(query, questionEnd + (additional == 1 ? 11 : 0));
        if (additional == 1) {
            Arrays.fill(response, questionEnd, response.length, (byte) 0);
            response[questionEnd + 2] = 41;
            int payload = Math.max(512, Math.min(1232, read16(query, questionEnd + 3)));
            response[questionEnd + 3] = (byte) (payload >>> 8);
            response[questionEnd + 4] = (byte) payload;
            response[questionEnd + 7] = (byte) (query[questionEnd + 7] & 0x80);
        }
        // Local error response; preserve recursion desired/checking disabled. No answers.
        int responseFlags = 0x8000 | code | (flags & 0x0110);
        response[2] = (byte) (responseFlags >>> 8);
        response[3] = (byte) responseFlags;
        return response;
    }

    private static boolean validOpt(byte[] query, int offset) {
        if (offset + 11 > query.length || query[offset] != 0 || read16(query, offset + 1) != 41
                || query[offset + 5] != 0 || query[offset + 6] != 0) return false;
        int end = offset + 11 + read16(query, offset + 9);
        if (end != query.length) return false;
        int cursor = offset + 11;
        while (cursor < end) {
            if (cursor + 4 > end) return false;
            int size = read16(query, cursor + 2);
            cursor += 4;
            if (size > end - cursor) return false;
            cursor += size;
        }
        return true;
    }

    private static int read16(byte[] bytes, int offset) {
        return ((bytes[offset] & 0xff) << 8) | (bytes[offset + 1] & 0xff);
    }

}
