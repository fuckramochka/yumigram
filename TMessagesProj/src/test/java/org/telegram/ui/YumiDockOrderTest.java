package org.telegram.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class YumiDockOrderTest {
    @Test
    public void movingDownPastTheNextRowActuallySwapsTheModules() {
        assertEquals(1, YumiDockOrder.insertionIndex(0, 1, 80, 100));
        assertEquals(0, YumiDockOrder.insertionIndex(0, 1, 20, 100));
        assertEquals(3, YumiDockOrder.insertionIndex(0, 3, 50, 100));
    }

    @Test
    public void movingUpCanLandBeforeOrAfterTheTarget() {
        assertEquals(0, YumiDockOrder.insertionIndex(3, 0, 20, 100));
        assertEquals(1, YumiDockOrder.insertionIndex(3, 0, 80, 100));
    }

    @Test
    public void droppingOntoTheSameModuleStaysPut() {
        assertEquals(2, YumiDockOrder.insertionIndex(2, 2, 20, 100));
        assertEquals(2, YumiDockOrder.insertionIndex(2, 2, 80, 100));
    }
}
