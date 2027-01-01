package com.example.tgtunnel;

// Main thread only. A second tunnel starting also ends a temporary hide.
final class PanelVisibility {
    private boolean temporary, telegram, vpn;

    void hide(boolean tgRunning, boolean vpnRunning) {
        telegram = tgRunning;
        vpn = vpnRunning;
        temporary = true;
    }

    boolean hidden(boolean disabled, boolean tgRunning, boolean vpnRunning) {
        if (disabled || (tgRunning && !telegram) || (vpnRunning && !vpn)) {
            temporary = false;
        }
        telegram = tgRunning;
        vpn = vpnRunning;
        return disabled || temporary;
    }
}
