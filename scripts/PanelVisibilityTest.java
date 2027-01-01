package com.example.tgtunnel;

// Compile alongside PanelVisibility.java and run with java -ea.
public class PanelVisibilityTest {
    public static void main(String[] args) {
        PanelVisibility panel = new PanelVisibility();
        assert !panel.hidden(false, false, false);
        panel.hide(false, false);
        assert panel.hidden(false, false, false);
        assert !panel.hidden(false, true, false);
        panel.hide(true, false);
        assert panel.hidden(false, true, false);
        assert !panel.hidden(false, true, true);
        panel.hide(true, true);
        assert panel.hidden(false, false, true);
        assert !panel.hidden(false, true, true);
        panel.hide(true, true);
        assert panel.hidden(false, false, false);
        assert panel.hidden(true, false, false);
        assert panel.hidden(true, false, true);
        assert panel.hidden(true, true, true);
        assert !panel.hidden(false, true, true);
        System.out.println("Panel visibility checks passed");
    }
}
