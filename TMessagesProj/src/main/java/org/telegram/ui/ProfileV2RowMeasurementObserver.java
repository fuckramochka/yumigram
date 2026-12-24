package org.telegram.ui;

import androidx.recyclerview.widget.RecyclerView;

/** Marks V2 row measurements stale when RecyclerView receives a real data change. */
public final class ProfileV2RowMeasurementObserver extends RecyclerView.AdapterDataObserver {
    private final Runnable invalidateMeasurements;

    public ProfileV2RowMeasurementObserver(Runnable invalidateMeasurements) {
        this.invalidateMeasurements = invalidateMeasurements;
    }

    @Override
    public void onChanged() {
        invalidateMeasurements.run();
    }

    @Override
    public void onItemRangeChanged(int positionStart, int itemCount) {
        invalidateNonEmpty(itemCount);
    }

    @Override
    public void onItemRangeInserted(int positionStart, int itemCount) {
        invalidateNonEmpty(itemCount);
    }

    @Override
    public void onItemRangeRemoved(int positionStart, int itemCount) {
        invalidateNonEmpty(itemCount);
    }

    @Override
    public void onItemRangeMoved(int fromPosition, int toPosition, int itemCount) {
        if (fromPosition != toPosition) {
            invalidateNonEmpty(itemCount);
        }
    }

    private void invalidateNonEmpty(int itemCount) {
        if (itemCount > 0) {
            invalidateMeasurements.run();
        }
    }
}
