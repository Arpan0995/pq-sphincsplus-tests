package com.example.pqsphincs;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.security.Signature;
import org.bouncycastle.pqc.jcajce.provider.BouncyCastlePQCProvider;
import org.bouncycastle.pqc.jcajce.spec.SPHINCSPlusParameterSpec;

/**
 * Demonstrates how to generate a SPHINCS+ key pair, sign a message and verify the signature using
 * Bouncy Castle’s PQC provider.  It also measures basic performance metrics (generation,
 * signing and verification times) and returns key/signature sizes.  You need to have the
 * Bouncy Castle provider on your classpath (bcprov or bcpqc jar) for this to work.
 */
public class SphincsPlusTest {

    /**
     * Holds the results of a SPHINCS+ performance test.
     */
    public static class Result {
        /** Time taken to generate the key pair (nanoseconds). */
        public long keygenTimeNs;
        /** Time taken to sign the message (nanoseconds). */
        public long signTimeNs;
        /** Time taken to verify the signature (nanoseconds). */
        public long verifyTimeNs;
        /** Encoded public key size (bytes). */
        public int publicKeySize;
        /** Encoded private key size (bytes). */
        public int privateKeySize;
        /** Signature size (bytes). */
        public int signatureSize;
    }

    /**
     * Runs a SPHINCS+ test for the given message and parameter set.
     *
     * @param message the message to sign
     * @param param   the SPHINCS+ parameter set to use (e.g. SPHINCSPlusParameterSpec.sha2_128f)
     * @return a result object containing timing and size information
     * @throws Exception if key generation, signing or verification fails
     */
    public static Result runTest(String message, SPHINCSPlusParameterSpec param) throws Exception {
        // Register the PQC provider.  This makes the SPHINCS+ algorithms available via JCA.
        Security.addProvider(new BouncyCastlePQCProvider());

        // Initialise a key‑pair generator for SPHINCS+.  Use the provider name “BCPQC”.
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("SPHINCSPlus", "BCPQC");
        kpg.initialize(param);

        // Measure key generation time.
        long t0 = System.nanoTime();
        KeyPair kp = kpg.generateKeyPair();
        long t1 = System.nanoTime();

        int pubSize = kp.getPublic().getEncoded().length;
        int privSize = kp.getPrivate().getEncoded().length;

        byte[] msgBytes = message.getBytes("UTF-8");

        // Sign the message and measure signing time.
        Signature signer = Signature.getInstance("SPHINCSPlus", "BCPQC");
        signer.initSign(kp.getPrivate());
        signer.update(msgBytes);
        long t2 = System.nanoTime();
        byte[] sig = signer.sign();
        long t3 = System.nanoTime();

        // Verify the signature and measure verification time.
        Signature verifier = Signature.getInstance("SPHINCSPlus", "BCPQC");
        verifier.initVerify(kp.getPublic());
        verifier.update(msgBytes);
        long t4 = System.nanoTime();
        boolean ok = verifier.verify(sig);
        long t5 = System.nanoTime();

        if (!ok) {
            throw new IllegalStateException("Signature verification failed");
        }

        Result res = new Result();
        res.keygenTimeNs = t1 - t0;
        res.signTimeNs = t3 - t2;
        res.verifyTimeNs = t5 - t4;
        res.publicKeySize = pubSize;
        res.privateKeySize = privSize;
        res.signatureSize = sig.length;
        return res;
    }

    /**
     * Entry point.  Runs the test with the SHA2‑128f parameter set and prints timing/size results.
     */
    public static void main(String[] args) throws Exception {
        Result r = runTest(
                "The quick brown fox jumps over the lazy dog",
                SPHINCSPlusParameterSpec.sha2_128f);
        System.out.printf("Key generation time (ms): %.3f\n", r.keygenTimeNs / 1_000_000.0);
        System.out.printf("Signing time (ms): %.3f\n", r.signTimeNs / 1_000_000.0);
        System.out.printf("Verification time (ms): %.3f\n", r.verifyTimeNs / 1_000_000.0);
        System.out.println("Public key size (bytes): " + r.publicKeySize);
        System.out.println("Private key size (bytes): " + r.privateKeySize);
        System.out.println("Signature size (bytes): " + r.signatureSize);
    }
}
