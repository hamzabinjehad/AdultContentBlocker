package app.hisn.android;

import android.content.Context;
import android.os.Build;
import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbPairingRequiredException;
import io.github.muntashirakon.adb.AdbStream;
import io.github.muntashirakon.adb.android.AdbMdns;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.bouncycastle.asn1.ASN1EncodableVector;
import org.bouncycastle.asn1.ASN1Integer;
import org.bouncycastle.asn1.DERBitString;
import org.bouncycastle.asn1.DERNull;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.asn1.x509.TBSCertificate;
import org.bouncycastle.asn1.x509.Time;
import org.bouncycastle.asn1.x509.V3TBSCertificateGenerator;

/**
 * The direct build's ADB client for the on-phone device-owner setup. It talks only to this
 * phone's own wireless debugging on the loopback address, with a key that never leaves the app's
 * private storage, and runs the three commands the setup needs. The Play build compiles
 * src/stayNone instead and carries none of this.
 *
 * Every method blocks; call them off the main thread.
 */
public final class StayAdb {
    private StayAdb() { }

    public static final boolean AVAILABLE = true;
    private static final String LOOPBACK = "127.0.0.1";
    private static final String KEY_FILE = "stay_adb.key";
    private static final String CERT_FILE = "stay_adb.crt";

    private static Manager manager;

    private static final class Manager extends AbsAdbConnectionManager {
        private final PrivateKey key;
        private final Certificate certificate;

        Manager(Context context) throws Exception {
            setApi(Build.VERSION.SDK_INT);
            setHostAddress(LOOPBACK);
            setTimeout(10, TimeUnit.SECONDS);
            File keyFile = new File(context.getFilesDir(), KEY_FILE);
            File certFile = new File(context.getFilesDir(), CERT_FILE);
            PrivateKey loadedKey = null;
            Certificate loadedCert = null;
            if (keyFile.exists() && certFile.exists()) {
                try {
                    loadedKey = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(readAll(keyFile)));
                    loadedCert = CertificateFactory.getInstance("X.509")
                            .generateCertificate(new ByteArrayInputStream(readAll(certFile)));
                } catch (Exception damaged) {
                    loadedKey = null;
                    loadedCert = null;
                }
            }
            if (loadedKey == null || loadedCert == null) {
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(2048, new SecureRandom());
                KeyPair pair = generator.generateKeyPair();
                byte[] encodedCert = selfSigned(pair);
                loadedKey = pair.getPrivate();
                loadedCert = CertificateFactory.getInstance("X.509")
                        .generateCertificate(new ByteArrayInputStream(encodedCert));
                writeAll(keyFile, loadedKey.getEncoded());
                writeAll(certFile, encodedCert);
            }
            key = loadedKey;
            certificate = loadedCert;
        }

        @Override protected PrivateKey getPrivateKey() { return key; }
        @Override protected Certificate getCertificate() { return certificate; }
        @Override protected String getDeviceName() { return BuildConfig.APP_NAME; }
    }

    /** A plain self-signed certificate; adbd only reads the public key out of it. */
    private static byte[] selfSigned(KeyPair pair) throws Exception {
        AlgorithmIdentifier algorithm = new AlgorithmIdentifier(PKCSObjectIdentifiers.sha256WithRSAEncryption, DERNull.INSTANCE);
        X500Name name = new X500Name("CN=" + BuildConfig.APP_NAME);
        long now = System.currentTimeMillis();
        V3TBSCertificateGenerator generator = new V3TBSCertificateGenerator();
        generator.setSerialNumber(new ASN1Integer(new BigInteger(63, new SecureRandom()).add(BigInteger.ONE)));
        generator.setSignature(algorithm);
        generator.setIssuer(name);
        generator.setSubject(name);
        generator.setStartDate(new Time(new Date(now - 24L * 60 * 60 * 1000)));
        generator.setEndDate(new Time(new Date(now + 20L * 365 * 24 * 60 * 60 * 1000)));
        generator.setSubjectPublicKeyInfo(SubjectPublicKeyInfo.getInstance(pair.getPublic().getEncoded()));
        TBSCertificate body = generator.generateTBSCertificate();
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(pair.getPrivate());
        signer.update(body.getEncoded("DER"));
        ASN1EncodableVector parts = new ASN1EncodableVector();
        parts.add(body);
        parts.add(algorithm);
        parts.add(new DERBitString(signer.sign()));
        return new DERSequence(parts).getEncoded("DER");
    }

    private static synchronized Manager manager(Context context) throws Exception {
        if (manager == null) manager = new Manager(context.getApplicationContext());
        return manager;
    }

    /** Finds one of this phone's own ADB services by its mDNS type; -1 when none answers in time. */
    private static int discover(Context context, String type, long millis) throws InterruptedException {
        AtomicInteger port = new AtomicInteger(-1);
        CountDownLatch found = new CountDownLatch(1);
        AdbMdns mdns = new AdbMdns(context.getApplicationContext(), type, (address, value) -> {
            if (value > 0) {
                port.set(value);
                found.countDown();
            }
        });
        mdns.start();
        try {
            found.await(millis, TimeUnit.MILLISECONDS);
        } finally {
            mdns.stop();
        }
        return port.get();
    }

    /** Result of a pairing attempt. */
    public static final int PAIRED = 0, NO_DIALOG = 1, WRONG_CODE = 2, PAIR_ERROR = 3;

    /**
     * Pairs with the code Android is showing right now. The pairing port only exists while
     * Android's "Pair device with pairing code" dialog is open.
     */
    public static int pair(Context context, String code) {
        return pair(context, code, 0);
    }

    /** As above, with the port already known (it is printed in the dialog), so nothing is searched for. */
    public static int pair(Context context, String code, int knownPort) {
        try {
            int port = knownPort > 0 ? knownPort : discover(context, AdbMdns.SERVICE_TYPE_TLS_PAIRING, 8000);
            if (port <= 0) return NO_DIALOG;
            return manager(context).pair(LOOPBACK, port, code) ? PAIRED : WRONG_CODE;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return PAIR_ERROR;
        } catch (Exception failed) {
            lastError = String.valueOf(failed);
            // A wrong code ends the encrypted exchange; the library reports that as an exception.
            return WRONG_CODE;
        } catch (LinkageError missing) {
            lastError = String.valueOf(missing);
            return PAIR_ERROR;
        }
    }

    private static volatile int connectPort = -1;
    private static AdbMdns connectWatch;

    /**
     * Gets everything slow out of the way while the person is still reading the screen: the key
     * (two seconds of arithmetic on a slow phone), the TLS and pairing libraries, and a standing
     * listener for the wireless-debugging port, so connecting later starts at once.
     */
    public static void warm(Context context) {
        try {
            manager(context);
            synchronized (StayAdb.class) {
                if (connectWatch == null) {
                    connectWatch = new AdbMdns(context.getApplicationContext(), AdbMdns.SERVICE_TYPE_TLS_CONNECT,
                            (address, value) -> connectPort = value);
                    connectWatch.start();
                }
            }
        } catch (Exception | LinkageError failed) {
            lastError = String.valueOf(failed);
        }
    }

    /** Stops the standing listener; called when the setup screen closes. */
    public static synchronized void cool() {
        if (connectWatch != null) {
            try { connectWatch.stop(); } catch (RuntimeException ignored) { }
            connectWatch = null;
        }
    }

    public static volatile String lastError = "";

    /** Result of a connection attempt. */
    public static final int CONNECTED = 0, NOT_PAIRED = 1, NO_SERVICE = 2, CONNECT_ERROR = 3;

    /** Connects to this phone's wireless debugging if not connected already. */
    public static synchronized int connect(Context context) {
        try {
            Manager adb = manager(context);
            if (adb.isConnected()) return CONNECTED;
            // The standing listener usually knows the port already; a stale one costs one failed
            // attempt and is looked up again.
            int known = connectPort;
            if (known > 0) {
                try {
                    if (adb.connect(LOOPBACK, known)) return CONNECTED;
                } catch (AdbPairingRequiredException unpaired) {
                    throw unpaired;
                } catch (Exception stale) {
                    drop();
                }
            }
            int port = discover(context, AdbMdns.SERVICE_TYPE_TLS_CONNECT, 6000);
            if (port <= 0) return NO_SERVICE;
            connectPort = port;
            return adb.connect(LOOPBACK, port) ? CONNECTED : CONNECT_ERROR;
        } catch (AdbPairingRequiredException unpaired) {
            return NOT_PAIRED;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return CONNECT_ERROR;
        } catch (Exception failed) {
            lastError = String.valueOf(failed);
            drop();
            return CONNECT_ERROR;
        } catch (LinkageError missing) {
            lastError = String.valueOf(missing);
            return CONNECT_ERROR;
        }
    }

    private static final String END_MARK = "__stay_end__";

    /**
     * Runs one shell command and returns everything it printed (stdout and stderr together), or
     * null when the phone could not be reached. Output is capped; these commands print little.
     *
     * The command is followed by an end mark, and the read happens on its own thread with a
     * deadline: adbd's "stream closed" notice can be missed, and a read that waited for it alone
     * would hold every later command behind it.
     */
    public static synchronized String shell(Context context, String command) {
        if (connect(context) != CONNECTED) return null;
        final AdbStream stream;
        try {
            stream = manager(context).openStream("shell:" + command + " 2>&1; echo " + END_MARK);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception failed) {
            lastError = String.valueOf(failed);
            drop();
            return null;
        }
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final CountDownLatch finished = new CountDownLatch(1);
        Thread reader = new Thread(() -> {
            byte[] buffer = new byte[8192];
            try (InputStream in = stream.openInputStream()) {
                int read;
                while ((read = in.read(buffer)) >= 0) {
                    synchronized (out) {
                        out.write(buffer, 0, read);
                        if (out.size() > 512 * 1024 || ended(out)) break;
                    }
                }
            } catch (IOException | RuntimeException closed) {
                // adbd closes the stream when the command ends; what was read is the answer.
            } finally {
                finished.countDown();
            }
        }, "stay-adb-read");
        reader.setDaemon(true);
        reader.start();
        boolean complete = false;
        try {
            complete = finished.await(20, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        try { stream.close(); } catch (Exception ignored) { }
        String text;
        synchronized (out) { text = new String(out.toByteArray(), StandardCharsets.UTF_8); }
        int mark = text.lastIndexOf(END_MARK);
        if (mark >= 0) return text.substring(0, mark);
        if (!complete) {
            // No answer in time: the connection is not trusted for the next command either.
            lastError = "timeout";
            drop();
            return text.isEmpty() ? null : text;
        }
        return text;
    }

    private static boolean ended(ByteArrayOutputStream out) {
        byte[] bytes = out.toByteArray();
        int from = Math.max(0, bytes.length - END_MARK.length() - 4);
        return new String(bytes, from, bytes.length - from, StandardCharsets.UTF_8).contains(END_MARK);
    }

    /** Closes the connection; the next call connects again. */
    public static synchronized void drop() {
        if (manager == null) return;
        try { manager.disconnect(); } catch (Exception ignored) { }
    }

    private static byte[] readAll(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) >= 0) out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }

    private static void writeAll(File file, byte[] bytes) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(bytes);
        }
    }
}
