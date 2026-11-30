package fr.jnda.android.flashalert.updates;

import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.signers.Ed25519Signer;
import org.bouncycastle.util.encoders.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Verifies Haoke v2 Android Ed25519 signed-update contract for Flash Alert (Haoke Edition):
 * 1. Real live production server-signed `none` envelope for fr.jnda.android.flashalert.haoke/stable,
 * 2. Real server-generated Android v2 contract lifecycle fixtures (none, published, withdrawn, rollback),
 * 3. FlashAlert identity/cert/compatibility/tamper/expiry/re-sign checks,
 * 4. Client debounce, single-ack, 24h later snooze, ignore, manual bypass, and fail-closed storage.
 */
public class HaokeUpdateTest {

    // Real production server-signed `none` envelope fetched from:
    // https://www.haoke.org/api/client-updates/v2/Android/fr.jnda.android.flashalert.haoke/stable
    private static final String LIVE_SIGNED_NONE_ENVELOPE =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-updates-000ef7a45a5a58d5\","
            + "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoiNjNhZTFhNWE3MGI3MmM3NyIsImFwcGxpY2F0aW9uSWQiOiJmci5qbmRhLmFuZHJvaWQuZmxhc2hhbGVydC5oYW9rZSIsImNoYW5uZWwiOiJzdGFibGUiLCJpZGVudGl0eSI6eyJraW5kIjoiYW5kcm9pZCIsImNlcnRpZmljYXRlU2hhMjU2IjoiNDllNTBmNzEwMWZlNTQ4OGFlNzY4MDM4YmQ4MmEwNTkxZjcyZTE5NWNiNzdjOGYyNzdiYzBhZGYxM2NlNGE3MCJ9LCJyZXZpc2lvbiI6MCwiaXNzdWVkQXQiOiIyMDI2LTExLTMwVDAwOjAwOjAwLjAwMFoiLCJleHBpcmVzQXQiOiIyMDI2LTEyLTAxVDAwOjAwOjAwLjAwMFoiLCJzdGF0dXMiOiJub25lIiwicmVsZWFzZSI6bnVsbH0=\","
            + "\"signature\":\"fHI70ez9Yrb//06XpK07bTgJsDUBTOga6I+P6Hycq/N1ct4Qo+nxyl4Ewyl27V72E94Qa2ZnSZtDfMi1PeKSDw==\"}";

    private static final String FLASHALERT_SW_ID = "63ae1a5a70b72c77";
    private static final String FLASHALERT_APP_ID = "fr.jnda.android.flashalert.haoke";
    private static final String FLASHALERT_CERT = "49e50f7101fe5488ae768038bd82a0591f72e195cb77c8f277bc0adf13ce4a70";
    private static final String TEST_ARTIFACT_SHA = "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc";

    // Standard server-v2 contract fixtures
    private static final long FIXTURE_NOW = 1791158400000L; // 2026-10-05T00:00:00.000Z
    private static final String FIXTURE_KEY_ID = "haoke-v2-isolated-test";
    private static final String FIXTURE_PUB_B64 = "8K/areUIrRnmHuxk/2IV6E2F714KSsrFl5r71luewbc=";
    private static final String FIXTURE_CERT = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    private static final String FIXTURE_NONE_JSON =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-v2-isolated-test\","
            + "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoidjItbXV1cWJyd2ctcHJvZHVjdCIsImFwcGxpY2F0aW9uSWQiOiJvcmcuaGFva2UudjJtdXVxYnJ3ZyIsImNoYW5uZWwiOiJzdGFibGUiLCJpZGVudGl0eSI6eyJraW5kIjoiYW5kcm9pZCIsImNlcnRpZmljYXRlU2hhMjU2IjoiYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYSJ9LCJyZXZpc2lvbiI6MCwiaXNzdWVkQXQiOiIyMDI2LTEwLTA1VDAwOjAwOjAwLjAwMFoiLCJleHBpcmVzQXQiOiIyMDI2LTEwLTA2VDAwOjAwOjAwLjAwMFoiLCJzdGF0dXMiOiJub25lIiwicmVsZWFzZSI6bnVsbH0=\","
            + "\"signature\":\"xpwkdRUWpwBWHHIij1SeX0RcQruAEQOw/tB9z4b9AnhG8Bj2hD4O86J2fMV3I3L/mVZ/CNZzeTs5vAm+xF52AA==\"}";

    private static final String FIXTURE_PUBLISHED_JSON =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-v2-isolated-test\","
            + "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoidjItbXV1cWJyd2ctcHJvZHVjdCIsImFwcGxpY2F0aW9uSWQiOiJvcmcuaGFva2UudjJtdXVxYnJ3ZyIsImNoYW5uZWwiOiJzdGFibGUiLCJpZGVudGl0eSI6eyJraW5kIjoiYW5kcm9pZCIsImNlcnRpZmljYXRlU2hhMjU2IjoiYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYSJ9LCJyZXZpc2lvbiI6MSwiaXNzdWVkQXQiOiIyMDI2LTEwLTA1VDAwOjAwOjAwLjAwMFoiLCJleHBpcmVzQXQiOiIyMDI2LTEwLTA2VDAwOjAwOjAwLjAwMFoiLCJzdGF0dXMiOiJwdWJsaXNoZWQiLCJyZWxlYXNlIjp7InJlbGVhc2VJZCI6InJlbGVhc2UtMSIsInNvZnR3YXJlSWQiOiJ2Mi1tdXVxYnJ3Zy1wcm9kdWN0IiwidmVyc2lvbkNvZGUiOjEwLCJ2ZXJzaW9uTmFtZSI6IjEuMCIsInB1Ymxpc2hlZEF0IjoiMjAyNi0xMC0wNVQwMDowMDowMC4wMDBaIiwibm90ZXMiOnsiemgiOiLpmpTnprvmtYvor5XniYjmnKwiLCJlbiI6Iklzb2xhdGVkIHRlc3QgcmVsZWFzZSJ9LCJwYWdlVXJsIjoiaHR0cHM6Ly9oYW9rZS5vcmcvc29mdHdhcmUvdjItbXV1cWJyd2ctcHJvZHVjdC9yZWxlYXNlcy92Mi9BbmRyb2lkL3N0YWJsZS9yZWxlYXNlLTEiLCJhcnRpZmFjdCI6eyJkaXN0cmlidXRpb24iOiJkaXJlY3QiLCJzaGEyNTYiOiJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiYmJiIiwic2l6ZUJ5dGVzIjoxMjM0NTYsIm1pbk9TIjoiMjMiLCJhcmNoaXRlY3R1cmVzIjpbImFybTY0LXY4YSJdLCJhY3Rpb25VcmwiOiJodHRwczovL2hhb2tlLm9yZy9hcGkvY2xpZW50LXVwZGF0ZXMvdjIvcmVsZWFzZXMvdjItbXV1cWJyd2ctcHJvZHVjdC9BbmRyb2lkL3N0YWJsZS9yZWxlYXNlLTEvZG93bmxvYWQifX19\","
            + "\"signature\":\"vVmJDWXjbDwGW5hbh1F9/B8NHnDnp3b+V4KvahONou0ulCb5E+jPiXbzAj8+yqsKkNiAMdRD+wBq/OeYuC8HAQ==\"}";

    private static final String FIXTURE_WITHDRAWN_JSON =
            "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-v2-isolated-test\","
            + "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoyLCJwbGF0Zm9ybSI6IkFuZHJvaWQiLCJzb2Z0d2FyZUlkIjoidjItbXV1cWJyd2ctcHJvZHVjdCIsImFwcGxpY2F0aW9uSWQiOiJvcmcuaGFva2UudjJtdXVxYnJ3ZyIsImNoYW5uZWwiOiJzdGFibGUiLCJpZGVudGl0eSI6eyJraW5kIjoiYW5kcm9pZCIsImNlcnRpZmljYXRlU2hhMjU2IjoiYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYWFhYSJ9LCJyZXZpc2lvbiI6MiwiaXNzdWVkQXQiOiIyMDI2LTEwLTA1VDAwOjAwOjAwLjAwMFoiLCJleHBpcmVzQXQiOiIyMDI2LTEwLTA2VDAwOjAwOjAwLjAwMFoiLCJzdGF0dXMiOiJ3aXRoZHJhd24iLCJyZWxlYXNlIjpudWxsfQ==\","
            + "\"signature\":\"G6oI3UXXdFllIK+Q2OiaAM/BJjsnvIm7MR48cxzEl+K6LYmIgXXv201+Mxh6wEsB779WrXrf/iJQI+SJ24msAA==\"}";

    private static HaokeUpdateVerifier.Config fixtureConfig() {
        return new HaokeUpdateVerifier.Config(
                "v2-muuqbrwg-product",
                "org.haoke.v2muuqbrwg",
                "stable",
                FIXTURE_CERT,
                Collections.singletonMap(FIXTURE_KEY_ID, FIXTURE_PUB_B64)
        );
    }

    private static byte[] signEnvelope(Ed25519PrivateKeyParameters priv, String keyId, JSONObject payload) throws Exception {
        byte[] payloadBytes = payload.toString().getBytes(StandardCharsets.UTF_8);
        Ed25519Signer signer = new Ed25519Signer();
        signer.init(true, priv);
        signer.update(payloadBytes, 0, payloadBytes.length);
        byte[] sig = signer.generateSignature();

        JSONObject env = new JSONObject();
        env.put("algorithm", "Ed25519");
        env.put("keyId", keyId);
        env.put("payload", Base64.toBase64String(payloadBytes));
        env.put("signature", Base64.toBase64String(sig));
        return env.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static JSONObject flashAlertPublishedPayload(
            long revision,
            long versionCode,
            String versionName,
            String issuedAt,
            String expiresAt,
            String minOs,
            String... abis
    ) throws Exception {
        JSONObject identity = new JSONObject()
                .put("kind", "android")
                .put("certificateSha256", FLASHALERT_CERT);

        JSONArray abiArr = new JSONArray();
        for (String a : abis) abiArr.put(a);

        String releaseId = "android-build-" + versionCode;
        JSONObject artifact = new JSONObject()
                .put("distribution", "direct")
                .put("sha256", TEST_ARTIFACT_SHA)
                .put("sizeBytes", 8183948L)
                .put("minOS", minOs)
                .put("architectures", abiArr)
                .put("actionUrl", "https://haoke.org/api/client-updates/v2/releases/" + FLASHALERT_SW_ID + "/Android/stable/" + releaseId + "/download");

        JSONObject release = new JSONObject()
                .put("releaseId", releaseId)
                .put("softwareId", FLASHALERT_SW_ID)
                .put("versionCode", versionCode)
                .put("versionName", versionName)
                .put("publishedAt", "2026-11-30T00:00:00.000Z")
                .put("notes", new JSONObject().put("zh", "新图标与光学信号仪界面全面升级").put("en", "New icon and Beacon Optical UI redesign"))
                .put("pageUrl", "https://haoke.org/software/" + FLASHALERT_SW_ID + "/releases/v2/Android/stable/" + releaseId)
                .put("artifact", artifact);

        return new JSONObject()
                .put("schemaVersion", 2)
                .put("platform", "Android")
                .put("softwareId", FLASHALERT_SW_ID)
                .put("applicationId", FLASHALERT_APP_ID)
                .put("channel", "stable")
                .put("identity", identity)
                .put("revision", revision)
                .put("issuedAt", issuedAt)
                .put("expiresAt", expiresAt)
                .put("status", "published")
                .put("release", release);
    }

    private static void expectFailure(String expectedCode, ThrowingRunnable r) {
        try {
            r.run();
            fail("Expected HaokeUpdateVerifier.Failure(" + expectedCode + ")");
        } catch (HaokeUpdateVerifier.Failure ex) {
            assertEquals(expectedCode, ex.code);
        } catch (Exception ex) {
            fail("Unexpected exception: " + ex);
        }
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    @Test
    public void verifiesRealLiveFlashAlertProductionSignedNoneEnvelope() throws Exception {
        HaokeUpdateVerifier.Config prodCfg = new HaokeUpdateVerifier.Config(
                FLASHALERT_SW_ID,
                FLASHALERT_APP_ID,
                "stable",
                FLASHALERT_CERT,
                Collections.singletonMap(HaokeUpdateConfig.TRUSTED_KEY_ID, HaokeUpdateConfig.TRUSTED_PUBLIC_KEY_BASE64)
        );
        HaokeUpdateVerifier.Device dev = new HaokeUpdateVerifier.Device(23384380L, 35, "arm64-v8a");
        long now = HaokeUpdateVerifier.time("2026-11-30T08:00:00.000Z");

        HaokeUpdateVerifier.Receipt receipt = HaokeUpdateVerifier.verify(
                LIVE_SIGNED_NONE_ENVELOPE.getBytes(StandardCharsets.UTF_8), prodCfg, dev, null, now);
        assertEquals("none", receipt.availability);
        assertNull(receipt.release);
        assertEquals(0L, receipt.checkpoint.revision);

        // Cross-product rejection: another app config MUST reject FlashAlert's live envelope
        HaokeUpdateVerifier.Config otherProduct = new HaokeUpdateVerifier.Config(
                "2b0084c050f2806f",
                "com.wrmndfzzy.atomize.haoke",
                "stable",
                FLASHALERT_CERT,
                Collections.singletonMap(HaokeUpdateConfig.TRUSTED_KEY_ID, HaokeUpdateConfig.TRUSTED_PUBLIC_KEY_BASE64)
        );
        expectFailure("IDENTITY_MISMATCH", () ->
                HaokeUpdateVerifier.verify(LIVE_SIGNED_NONE_ENVELOPE.getBytes(StandardCharsets.UTF_8), otherProduct, dev, null, now));

        // QA channel config MUST reject stable envelope
        HaokeUpdateVerifier.Config qaCfg = new HaokeUpdateVerifier.Config(
                FLASHALERT_SW_ID,
                FLASHALERT_APP_ID,
                "qa",
                FLASHALERT_CERT,
                Collections.singletonMap(HaokeUpdateConfig.TRUSTED_KEY_ID, HaokeUpdateConfig.TRUSTED_PUBLIC_KEY_BASE64)
        );
        expectFailure("IDENTITY_MISMATCH", () ->
                HaokeUpdateVerifier.verify(LIVE_SIGNED_NONE_ENVELOPE.getBytes(StandardCharsets.UTF_8), qaCfg, dev, null, now));
    }

    @Test
    public void verifiesRealServerAndroidFixturesLifecycle() throws Exception {
        HaokeUpdateVerifier.Config cfg = fixtureConfig();
        HaokeUpdateVerifier.Device dev = new HaokeUpdateVerifier.Device(5, 35, "arm64-v8a");

        HaokeUpdateVerifier.Receipt r0 = HaokeUpdateVerifier.verify(
                FIXTURE_NONE_JSON.getBytes(StandardCharsets.UTF_8), cfg, dev, null, FIXTURE_NOW + 1000L);
        assertEquals("none", r0.availability);
        assertNull(r0.release);
        assertEquals(0L, r0.checkpoint.revision);

        HaokeUpdateVerifier.Receipt r1 = HaokeUpdateVerifier.verify(
                FIXTURE_PUBLISHED_JSON.getBytes(StandardCharsets.UTF_8), cfg, dev, r0.checkpoint, FIXTURE_NOW + 2000L);
        assertEquals("available", r1.availability);
        assertNotNull(r1.release);
        assertEquals(10L, r1.release.versionCode);
        assertEquals("隔离测试版本", r1.release.notesZh);
        assertEquals("Isolated test release", r1.release.notesEn);

        HaokeUpdateVerifier.Receipt r2 = HaokeUpdateVerifier.verify(
                FIXTURE_WITHDRAWN_JSON.getBytes(StandardCharsets.UTF_8), cfg, dev, r1.checkpoint, FIXTURE_NOW + 3000L);
        assertEquals("withdrawn", r2.availability);
        assertNull(r2.release);

        expectFailure("REVISION_ROLLBACK", () ->
                HaokeUpdateVerifier.verify(
                        FIXTURE_PUBLISHED_JSON.getBytes(StandardCharsets.UTF_8), cfg, dev, r2.checkpoint, FIXTURE_NOW + 4000L));
    }

    @Test
    public void rejectsTamperedSignatureWrongCertAndExpiry() throws Exception {
        HaokeUpdateVerifier.Config cfg = fixtureConfig();
        HaokeUpdateVerifier.Device dev = new HaokeUpdateVerifier.Device(5, 35, "arm64-v8a");

        String badSig = FIXTURE_PUBLISHED_JSON.replace("vVmJDWX", "vVmJDWY");
        expectFailure("INVALID_SIGNATURE", () ->
                HaokeUpdateVerifier.verify(badSig.getBytes(StandardCharsets.UTF_8), cfg, dev, null, FIXTURE_NOW + 1000L));

        HaokeUpdateVerifier.Config wrongCert = new HaokeUpdateVerifier.Config(
                "v2-muuqbrwg-product", "org.haoke.v2muuqbrwg", "stable", FLASHALERT_CERT,
                Collections.singletonMap(FIXTURE_KEY_ID, FIXTURE_PUB_B64));
        expectFailure("IDENTITY_MISMATCH", () ->
                HaokeUpdateVerifier.verify(FIXTURE_PUBLISHED_JSON.getBytes(StandardCharsets.UTF_8), wrongCert, dev, null, FIXTURE_NOW + 1000L));

        expectFailure("EXPIRED_OR_FUTURE", () ->
                HaokeUpdateVerifier.verify(FIXTURE_PUBLISHED_JSON.getBytes(StandardCharsets.UTF_8), cfg, dev, null, FIXTURE_NOW + 2 * HaokeUpdateVerifier.DAY_MS));
    }

    @Test
    public void enforcesCompatibilityResigningDebounceAckLaterIgnoreAndFailClosedStorage() throws Exception {
        Ed25519PrivateKeyParameters priv = new Ed25519PrivateKeyParameters(new SecureRandom());
        String pubB64 = Base64.toBase64String(priv.generatePublicKey().getEncoded());
        HaokeUpdateVerifier.Config cfg = new HaokeUpdateVerifier.Config(
                FLASHALERT_SW_ID,
                FLASHALERT_APP_ID,
                "stable",
                FLASHALERT_CERT,
                Collections.singletonMap(HaokeUpdateConfig.TRUSTED_KEY_ID, pubB64)
        );
        HaokeUpdateVerifier.Device dev = new HaokeUpdateVerifier.Device(23384380L, 35, "arm64-v8a");
        long t0 = HaokeUpdateVerifier.time("2026-11-30T12:00:00.000Z");
        AtomicLong clock = new AtomicLong(t0);

        byte[] env = signEnvelope(priv, HaokeUpdateConfig.TRUSTED_KEY_ID,
                flashAlertPublishedPayload(1, 23384381L, "3.0.3-haoke.2",
                        "2026-11-30T11:00:00.000Z", "2026-12-01T23:00:00.000Z", "24", "arm64-v8a", "armeabi-v7a"));

        // Compatibility checks
        assertEquals("current", HaokeUpdateVerifier.verify(
                env, cfg, new HaokeUpdateVerifier.Device(23384381L, 35, "arm64-v8a"), null, t0).availability);
        assertEquals("incompatible", HaokeUpdateVerifier.verify(
                env, cfg, new HaokeUpdateVerifier.Device(23384380L, 23, "arm64-v8a"), null, t0).availability);
        assertEquals("incompatible", HaokeUpdateVerifier.verify(
                env, cfg, new HaokeUpdateVerifier.Device(23384380L, 35, "x86_64"), null, t0).availability);

        AtomicReference<String> persisted = new AtomicReference<>(null);
        AtomicBoolean failWrites = new AtomicBoolean(false);
        HaokeUpdateClient.Store memStore = new HaokeUpdateClient.Store() {
            @Override public String read() { return persisted.get(); }
            @Override public boolean write(String json) {
                if (failWrites.get()) return false;
                persisted.set(json);
                return true;
            }
        };
        HaokeUpdateClient.Fetcher fetcher = new HaokeUpdateClient.Fetcher() {
            @Override public byte[] fetch(long generation) { return env; }
            @Override public void cancel() {}
        };

        HaokeUpdateClient client = new HaokeUpdateClient(cfg, dev, memStore, fetcher, clock::get);
        client.setAllowed(true);

        HaokeUpdateClient.Result r1 = client.check(false);
        assertEquals("available", r1.kind);
        assertNotNull(r1.release);

        // Within 60s -> throttled; manual bypasses
        clock.set(t0 + 15_000L);
        assertEquals("throttled", client.check(false).kind);
        assertEquals("available", client.check(true).kind);

        // Present acknowledges version once
        AtomicInteger showCount = new AtomicInteger(0);
        assertTrue(client.present(showCount::incrementAndGet, true));
        assertEquals(1, showCount.get());
        assertNotNull(client.pageUrlFromUserGesture());

        clock.set(t0 + 80_000L);
        assertEquals("suppressed", client.check(false).kind);

        // Later re-arms after 24h
        assertEquals("available", client.check(true).kind);
        assertTrue(client.later());

        clock.set(t0 + 100_000L + HaokeUpdateVerifier.DAY_MS + 61_000L);
        byte[] envDay2 = signEnvelope(priv, HaokeUpdateConfig.TRUSTED_KEY_ID,
                flashAlertPublishedPayload(1, 23384381L, "3.0.3-haoke.2",
                        "2026-12-01T11:00:00.000Z", "2026-12-02T23:00:00.000Z", "24", "arm64-v8a", "armeabi-v7a"));
        HaokeUpdateClient clientDay2 = new HaokeUpdateClient(cfg, dev, memStore, new HaokeUpdateClient.Fetcher() {
            @Override public byte[] fetch(long g) { return envDay2; }
            @Override public void cancel() {}
        }, clock::get);
        clientDay2.setAllowed(true);
        assertEquals("available", clientDay2.check(false).kind);

        // Ignore suppresses permanently for auto checks while manual still works
        assertTrue(clientDay2.ignore());
        clock.addAndGet(120_000L);
        assertEquals("suppressed", clientDay2.check(false).kind);
        assertEquals("available", clientDay2.check(true).kind);

        // Storage write failure fails closed
        failWrites.set(true);
        HaokeUpdateClient.Result rFail = clientDay2.check(true);
        assertEquals("error", rFail.kind);
        assertEquals("STORAGE_UNAVAILABLE", rFail.errorCode);
        assertFalse(clientDay2.present(showCount::incrementAndGet, true));
    }
}
