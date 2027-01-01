package org.telegram.utils.roundvideo;

/** Keeps the protocol/secret-chat path unchanged; opt-in only affects the local recorder. */
public final class RoundVideoEffectsPolicy {
    private RoundVideoEffectsPolicy() {}

    public static boolean usePlainRound(boolean secretChat, boolean serverEnabled, boolean localExperiment) {
        return secretChat || !(serverEnabled || localExperiment);
    }
}
