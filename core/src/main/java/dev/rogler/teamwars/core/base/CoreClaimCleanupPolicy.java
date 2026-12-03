package dev.rogler.teamwars.core.base;

/** Management of a *previously recorded* auto-claim receipt; never unclaim foreign claims. */
public final class CoreClaimCleanupPolicy {
    private CoreClaimCleanupPolicy() {}
    public enum Action { UNCLAIM_OWN, FORGET_OBSOLETE_RECEIPT, KEEP_MANUALLY_LOADED }
    public static Action decide(boolean claimExists, boolean ownerIsOriginalTeam) {
        return decide(claimExists, ownerIsOriginalTeam, false);
    }
    public static Action decide(boolean claimExists, boolean ownerIsOriginalTeam, boolean manuallyLoaded) {
        if (!claimExists || !ownerIsOriginalTeam) return Action.FORGET_OBSOLETE_RECEIPT;
        return manuallyLoaded ? Action.KEEP_MANUALLY_LOADED : Action.UNCLAIM_OWN;
    }
}
