package dev.rogler.teamwars.core.base;

public class CoreClaimCleanupPolicyTests {
    public static void main(String[] args){
        int n=0;
        for(boolean exists:new boolean[]{false,true})for(boolean owned:new boolean[]{false,true}){
            var action=CoreClaimCleanupPolicy.decide(exists,owned);
            boolean safe=(action==CoreClaimCleanupPolicy.Action.UNCLAIM_OWN)==(exists&&owned);
            if(!safe)throw new AssertionError("claim ownership cleanup");n++;
        }
        if (CoreClaimCleanupPolicy.decide(true,true,true) != CoreClaimCleanupPolicy.Action.KEEP_MANUALLY_LOADED)
            throw new AssertionError("manual FTB load must survive Core claim cleanup");
        if (CoreClaimCleanupPolicy.decide(true,false,true) != CoreClaimCleanupPolicy.Action.FORGET_OBSOLETE_RECEIPT)
            throw new AssertionError("foreign FTB load cannot transfer an obsolete receipt");
        System.out.println("v0.9.2 CoreClaimCleanupPolicyTests: "+(n+2)+" checks OK");
    }
}
