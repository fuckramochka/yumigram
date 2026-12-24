package org.telegram.ui;

import android.view.ViewGroup;

import androidx.recyclerview.widget.RecyclerView;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;

/** Uses the project's real RecyclerView Adapter notification API, without a signed-in profile. */
public class ProfileV2RowMeasurementObserverTest {
    @Test
    public void dataEventsInvalidateMeasurementAndUnregisterStopsDelivery() {
        AtomicInteger cachedWidth = new AtomicInteger(320);
        AtomicInteger calls = new AtomicInteger();
        ProfileV2RowMeasurementObserver observer = new ProfileV2RowMeasurementObserver(() -> {
            cachedWidth.set(0);
            calls.incrementAndGet();
        });
        RecyclerView.Adapter<RecyclerView.ViewHolder> adapter = new RecyclerView.Adapter<>() {
            @Override
            public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
                throw new AssertionError("Data notifications require no view creation");
            }

            @Override
            public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
                throw new AssertionError("Data notifications require no binder");
            }

            @Override
            public int getItemCount() {
                return 10;
            }
        };
        adapter.registerAdapterDataObserver(observer);
        Runnable[] updates = {
                adapter::notifyDataSetChanged,
                () -> adapter.notifyItemChanged(3),
                () -> adapter.notifyItemChanged(3, new Object()),
                () -> adapter.notifyItemInserted(4),
                () -> adapter.notifyItemRemoved(4),
                () -> adapter.notifyItemMoved(2, 6)
        };
        for (int i = 0; i < updates.length; i++) {
            cachedWidth.set(320);
            updates[i].run();
            assertEquals(0, cachedWidth.get());
            assertEquals(i + 1, calls.get());
        }
        cachedWidth.set(320);
        adapter.unregisterAdapterDataObserver(observer);
        adapter.notifyDataSetChanged();
        assertEquals(320, cachedWidth.get());
        assertEquals(updates.length, calls.get());
    }
}
