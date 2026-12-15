package app.hisn.core;

import java.nio.charset.StandardCharsets;
import java.util.Collections;

/** SafeSearch CNAME answers preserve the question, carry the target's addresses and never ask
 * the resolver for the unrestricted name. */
public final class DnsPolicyRewriteTest {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    private static DnsPolicy policy() {
        DomainPolicy domains = new DomainPolicy(Collections.singleton("blocked.example"),
                Collections.singleton("safe.blocked.example"));
        return new DnsPolicy(domains::evaluate, SafeSearch::target);
    }

    public static void main(String[] args) throws Exception {
        DnsPolicy policy = policy();
        byte[] query = DnsPolicyTest.query("www.google.com", 1);
        DnsPolicy.Result result = policy.evaluate(query);
        check(result.action == DnsPolicy.Action.REWRITE, "www.google.com was not rewritten");
        check("forcesafesearch.google.com".equals(result.rewriteTarget), "Google target");
        check(result.response[6] == 0 && result.response[7] == 1, "one CNAME answer");
        check((result.response[2] & 0xff) == 0x81 && (result.response[3] & 0xff) == 0x80,
                "rewrite response flags");
        String text = new String(result.response, StandardCharsets.ISO_8859_1);
        check(text.contains("forcesafesearch") && text.contains("google"), "CNAME name missing");
        check(result.response[result.response.length - 1] == 0, "CNAME not terminated");
        check(result.response.length > query.length, "CNAME answer omitted");

        check(policy.evaluate(DnsPolicyTest.query("www.google.com", 28)).action
                == DnsPolicy.Action.REWRITE, "AAAA not rewritten");
        check(policy.evaluate(DnsPolicyTest.query("www.google.com", 15)).action
                == DnsPolicy.Action.FORWARD, "MX should not be rewritten");
        check(policy.evaluate(DnsPolicyTest.query("google.co.uk", 1)).action
                == DnsPolicy.Action.REWRITE, "published country Google left unrestricted");
        check(policy.evaluate(DnsPolicyTest.query("mail.google.com", 1)).action
                == DnsPolicy.Action.FORWARD, "another Google service rewritten");
        check(policy.evaluate(DnsPolicyTest.query("blocked.example", 1)).action
                == DnsPolicy.Action.BLOCK, "blocked domain rewritten");
        check(new DnsPolicy(hostname -> DomainPolicy.Decision.ALLOW)
                .evaluate(query).action == DnsPolicy.Action.FORWARD, "null rewriter rewrote");

        // An address question is answered with the alias AND the target's addresses. Android's
        // resolver does not ask again for an alias that arrives alone, so a bare alias made the
        // search engine unreachable. Only the target's name goes upstream, never the name asked for.
        final String[] asked = new String[1];
        final int[] askedType = new int[1];
        DnsExchange exchange = new DnsExchange(policy, request -> {
            DnsPolicy.Question upstream = DnsPolicy.parse(request);
            check(upstream != null, "the upstream query is a plain supported question");
            asked[0] = upstream.name;
            askedType[0] = upstream.type;
            // forcesafesearch.google.com. CNAME hop.example. ; hop A 216.239.38.120 ; hop A 216.239.38.121 ; an AAAA to ignore
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            out.write(request, 0, request.length);
            byte[] hop = {(byte) 0xc0, 0x0c, 0, 5, 0, 1, 0, 0, 0, 60, 0, 13, 3, 'h', 'o', 'p', 7, 'e', 'x', 'a', 'm', 'p', 'l', 'e', 0};
            out.write(hop, 0, hop.length);
            int hopName = request.length + 12;
            for (int last : new int[] {120, 121}) {
                byte[] a = {(byte) (0xc0 | (hopName >>> 8)), (byte) hopName, 0, 1, 0, 1, 0, 1, 0x51, (byte) 0x80, 0, 4,
                        (byte) 216, (byte) 239, 38, (byte) last};
                out.write(a, 0, a.length);
            }
            byte[] six = {(byte) 0xc0, 0x0c, 0, 28, 0, 1, 0, 0, 0, 60, 0, 16, 0x20, 1, 0x48, 0x60, 0x48, 2, 0, 0x32, 0, 0, 0, 0, 0, 0, 0, 0x78};
            out.write(six, 0, six.length);
            byte[] reply = out.toByteArray();
            reply[2] = (byte) 0x81; reply[3] = (byte) 0x80;
            reply[6] = 0; reply[7] = 4;
            return reply;
        });
        DnsExchange.PreparedQuery prepared = exchange.prepare(query);
        check(prepared.localAnswer() == null, "an address alias waits for the target's addresses");
        DnsExchange.Resolution resolution = exchange.resolvePrepared(prepared);
        check("forcesafesearch.google.com".equals(asked[0]) && askedType[0] == 1,
                "only the SafeSearch target is asked upstream, with the same record type");
        check(resolution.rewrite && !resolution.blocked && resolution.answer != null, "exchange did not return the alias");
        byte[] answer = resolution.answer;
        check(answer[0] == query[0] && answer[1] == query[1], "the client's transaction id is kept");
        check(answer[6] == 0 && answer[7] == 3, "alias plus two addresses, the other record type left out");
        for (int i = 12; i < query.length; i++) check(answer[i] == query[i], "the question is preserved");
        int bare = result.response.length;
        for (int i = 2; i < bare; i++) if (i != 7) check(answer[i] == result.response[i], "the alias record is unchanged");
        int target = query.length + 12;
        int at = bare;
        for (int last : new int[] {120, 121}) {
            check((answer[at] & 0xff) == (0xc0 | (target >>> 8)) && (answer[at + 1] & 0xff) == (target & 0xff),
                    "each address is owned by the alias target");
            check(answer[at + 3] == 1 && answer[at + 5] == 1, "address record type and class");
            check(answer[at + 6] == 0 && answer[at + 7] == 0 && answer[at + 8] == 1 && answer[at + 9] == 0x2c,
                    "an address never outlives the alias (300 s)");
            check(answer[at + 11] == 4 && (answer[at + 12] & 0xff) == 216 && (answer[at + 15] & 0xff) == last, "address bytes");
            at += 16;
        }
        check(at == answer.length, "nothing else is appended");

        // The same question for IPv6 asks for and returns only IPv6 addresses.
        DnsExchange.Resolution six = exchange.resolveDetailed(DnsPolicyTest.query("www.google.com", 28));
        check(askedType[0] == 28 && six.answer[7] == 2 && six.answer.length == DnsPolicy.parse(DnsPolicyTest.query("www.google.com", 28)).end
                + 12 + 28 + 12 + 16, "IPv6 alias carries the target's IPv6 address");

        // HTTPS/SVCB questions keep the alias alone: it only has to hide endpoint hints.
        asked[0] = null;
        DnsExchange.PreparedQuery https = exchange.prepare(DnsPolicyTest.query("www.google.com", 65));
        check(https.localAnswer() != null && https.localAnswer().rewrite && asked[0] == null, "an HTTPS alias stays local");

        // A resolver that fails for the target fails the question; it is never answered unrestricted.
        DnsExchange failing = new DnsExchange(policy, request -> { throw new java.io.IOException("resolver down"); });
        boolean failed = false;
        try { failing.resolveDetailed(query); } catch (java.io.IOException expected) { failed = true; }
        check(failed, "no answer without the target's addresses");
        // A target with no address of this type is an alias alone, which reads as "no such record".
        DnsExchange empty = new DnsExchange(policy, request -> {
            byte[] reply = request.clone();
            reply[2] = (byte) 0x81; reply[3] = (byte) 0x80;
            return reply;
        });
        check(empty.resolveDetailed(query).answer[7] == 1, "no addresses: the alias alone");
        System.out.println("DnsPolicyRewrite tests passed: SafeSearch alias is typed, question-preserving, "
                + "carries the target's addresses and never asks for the unrestricted name");
    }
}
