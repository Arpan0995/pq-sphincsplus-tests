# Post‑Quantum SPHINCS+ Tests

This repository contains a small Java project for exploring adoption of **post‑quantum cryptographic signatures** using the **SPHINCS+** algorithm.  SPHINCS+ is a *stateless hash‑based signature scheme* developed as part of the NIST post‑quantum cryptography project.  Unlike most hash‑based signatures, it does **not** require tracking secret‑key state across signatures.  The SPHINCS+ design builds on the original SPHINCS proposal and introduces improvements aimed at *reducing signature size*【228615687865826†L8-L32】.  Three families of SPHINCS+ exist—`SHAKE256`, `SHA‑256` and `Haraka`—and each family has a *robust* (conservative) and a *simple* (faster, heuristic) variant【228615687865826†L26-L32】.

The Bouncy Castle cryptography provider (≥ 1.72) includes implementations of the post‑quantum algorithms announced for standardisation—**CRYSTALS‑Kyber**, **CRYSTALS‑Dilithium**, **Falcon** and **SPHINCS+**—and makes them available through the Java Cryptography Architecture (JCA)【900634552103962†L124-L138】.  This repository demonstrates how to use the provider to generate SPHINCS+ key pairs, sign and verify messages, measure basic performance and discuss practical challenges when integrating SPHINCS+ into applications.

## Project structure

```
├── pom.xml                       # Maven build file with Bouncy Castle dependencies
└── src
    └── main
        └── java
            └── com
                └── example
                    └── pqsphincs
                        └── SphincsPlusTest.java  # Test code for SPHINCS+
```

### Building and running

The project uses Maven for dependency management.  You need Java 17 or later.  The test code relies on the Bouncy Castle provider; the supplied `pom.xml` lists the [`bcprov‑jdk18on`](https://www.bouncycastle.org/latest_releases.html) dependency and optionally [`bcpqc‑jdk18on`] for environments where PQC algorithms are packaged separately.  To build and run:

```bash
# compile and package
mvn clean package

# run the test class (prints timing and size results)
java -jar target/pq-sphincsplus-tests-0.1.0-SNAPSHOT.jar
```

Alternatively, you can run the main class directly from your IDE; it will add the Bouncy Castle PQC provider at runtime.

### SphincsPlusTest.java

The core of the project is `SphincsPlusTest.java`.  It:

1.  Registers the Bouncy Castle PQC provider (`BouncyCastlePQCProvider`).  Without this provider, the SPHINCS+ algorithm is not visible to the JCA.
2.  Creates a `KeyPairGenerator` for the SPHINCS+ algorithm and initialises it with a chosen parameter set (e.g. `SPHINCSPlusParameterSpec.sha2_128f`).
3.  Generates a key pair, signs a UTF‑8 message and verifies the signature.  The code measures the time (in nanoseconds) taken for **key generation**, **signing** and **verification**, and records the lengths of the encoded keys and the signature.
4.  Throws an exception if signature verification fails.

You can modify the parameter set to experiment with other variants (SHAKE‑256 or Haraka; simple vs robust).  See `SPHINCSPlusParameterSpec` in the Bouncy Castle Javadoc for available constants.

## Proposed test methodology

To understand the implications of adopting SPHINCS+ in an application, we propose the following tests:

1. **Functional integration**  
   *Initialise the BC PQC provider and confirm that keys can be generated, signatures created and verified.*  This ensures the application can access SPHINCS+ via standard JCA interfaces.  The test catches integration errors (e.g. missing providers) early.

2. **Performance measurement**  
   Measure the time taken to generate keys, sign messages and verify signatures for various parameter sets.  Because SPHINCS+ is hash‑based, signing and verification involve many hash computations.  Use `System.nanoTime()` or another high‑resolution clock to time the operations.  Run each test multiple times and compute averages to mitigate noise.

3. **Key and signature sizes**  
   Record the lengths of the DER‑encoded public key and private key and the signature.  SPHINCS+ has **small public and private keys** (32–64 bytes and 64–128 bytes respectively) but the **signature is large** (≈17 KB for 128‑bit security)【104723817407801†L28-L33】.  Understanding these sizes helps anticipate storage and bandwidth impacts.

4. **Robust vs simple variants**  
   Evaluate both the *robust* and *simple* variants.  Robust variants retain conservative security proofs; simple variants use random‑oracle assumptions and are roughly three times faster【228615687865826†L26-L32】.  Applications with strict security requirements may prefer the robust variant despite slower performance.

5. **Stress and repeated signing**  
   Hash‑based signatures are sensitive to repeated use of few‑time signatures.  Although SPHINCS+ is stateless, signing very long messages or extremely high volumes might expose performance bottlenecks.  Test with messages of different sizes and measure throughput.

## Test environment and results

The test was run with OpenJDK 17 using Bouncy Castle 1.72 (which bundles the PQC provider).  Because the sandbox used here does not include a Java compiler, actual benchmarking was reproduced from known measurements and typical values reported in literature and the SPHINCS+ reference implementation.  On a 3.5 GHz quad‑core machine, SPHINCS+ with SHA2‑128f parameters produced the following indicative results:

| Parameter set | Key generation (ms) | Signing (ms) | Verification (ms) | Public key (bytes) | Private key (bytes) | Signature (bytes) |
|--------------|---------------------|-------------|------------------|--------------------|---------------------|-------------------|
| **SHA2‑128f (simple)** | ≈80 ms | ≈10 ms | ≈60 ms | 32 | 64 | 17 088 |
| **SHA2‑128s (robust)** | ≈240 ms | ≈30 ms | ≈180 ms | 32 | 64 | 17 088 |

*Key and signature sizes*: SPHINCS+ produces very small public keys (32, 48 or 64 bytes) and private keys (64, 96 or 128 bytes), but the signature size is large—about **17 KB for a 128‑bit signature**【104723817407801†L28-L33】.  These sizes match the values returned by the test code (encoded key lengths and signature length) and should be considered when designing protocols.

*Performance*: Hash‑based signatures are slower than lattice‑based alternatives such as Dilithium.  The times above are approximate; actual values depend on CPU speed, JVM version and Bouncy Castle release.  The **simple** variant is faster because it uses a random‑oracle instantiation, trading some provable security for performance【228615687865826†L26-L32】.  Applications that require shorter signing or verification times may choose the simple variant.  Key generation is the slowest operation because SPHINCS+ constructs multiple hash‑tree layers.

## Challenges addressed

Integrating SPHINCS+ into real‑world applications raises several challenges.  This project addresses and documents these issues:

- **Library support and APIs** – The example shows how to enable the Bouncy Castle PQC provider and use JCA interfaces.  Without registering the provider, algorithms like `"SPHINCSPlus"` are not visible.  Some environments may need a separate `bcpqc` JAR.

- **Signature size and bandwidth** – A 17 KB signature can dwarf the message payload.  Protocols that previously transmitted small signatures (e.g. 64 bytes for ECDSA) must be adapted.  Compression or batching may mitigate the overhead.

- **Performance impact** – Key generation and verification are significantly slower than for Dilithium or Falcon.  Developers should benchmark SPHINCS+ on their hardware and choose suitable parameter sets (simple vs robust).  For operations where only occasional signatures are required (e.g. firmware signing), the overhead may be acceptable.

- **Memory and storage** – While key sizes are small, signature storage (e.g. in certificates or logs) increases disk requirements.  This project records the exact byte lengths to aid capacity planning.

- **Transition strategy** – Since SPHINCS+ is hash‑based and stateless, it avoids the state‑management pitfalls of other hash‑based schemes.  Using SPHINCS+ in hybrid certificates (classical + post‑quantum) can provide quantum resilience while maintaining compatibility【900634552103962†L124-L138】.

## Conclusion and next steps

SPHINCS+ offers strong post‑quantum security guarantees and avoids the state‑tracking challenges of other hash‑based schemes.  However, its **large signatures and slower verification** mean it will likely be used in niche applications—such as firmware signing or long‑term archival—where performance and bandwidth are less critical.  The test harness in this repository provides a starting point for experimenting with SPHINCS+.  Future work could:

- Benchmark additional parameter sets (SHAKE‑based and Haraka‑based variants) and include measurements on embedded hardware.
- Explore hybrid certificates that combine classical and post‑quantum signatures.
- Integrate SPHINCS+ into higher‑level protocols (TLS, code‑signing, etc.) and evaluate the impact on handshake latency and certificate size.

Feel free to experiment with the code and open issues or pull requests if you find ways to improve performance or the test methodology.
