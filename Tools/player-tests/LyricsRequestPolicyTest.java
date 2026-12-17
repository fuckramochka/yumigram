package org.telegram.ui.music;

public final class LyricsRequestPolicyTest {
    private static final class FakeProvider {
        int requests;
        boolean owner = true;
        boolean online = true;
        boolean sameAccount = true;

        void attempt() {
            if (LyricsRequestPolicy.permits(sameAccount, () -> owner, () -> online)) requests++;
        }
    }

    private static void expect(int expected, FakeProvider provider) {
        if (provider.requests != expected) throw new AssertionError("Expected " + expected + " provider requests");
    }

    public static void main(String[] args) {
        FakeProvider provider = new FakeProvider();
        provider.attempt();
        expect(1, provider);

        Runnable queued = provider::attempt;
        provider.online = false; // disable online lyrics while exact/search work is queued
        queued.run();
        expect(1, provider);

        provider.online = true; // replacement account has opted in, original owner is gone
        provider.owner = false;
        queued.run();
        expect(1, provider);

        provider.owner = true;
        provider.sameAccount = false;
        queued.run();
        expect(1, provider);

        provider.sameAccount = true;
        provider.attempt();
        expect(2, provider);
        System.out.println("LyricsRequestPolicy: 5 fake-provider assertions passed");
    }
}
