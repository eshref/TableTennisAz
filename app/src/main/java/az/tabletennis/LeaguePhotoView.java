package az.tabletennis;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.util.LruCache;
import android.view.Gravity;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class LeaguePhotoView extends FrameLayout {
    private final Loader loader;
    private final String path;
    private final boolean online;
    private final boolean thumbnail;
    private final ImageView image;
    private final TextView status;
    private final Rect visible = new Rect();
    private final ViewTreeObserver.OnPreDrawListener checkVisibility = this::loadWhenVisible;
    private Future<?> pending;
    private int binding;

    LeaguePhotoView(Context context, Loader loader, String path, boolean online, boolean thumbnail) {
        super(context);
        this.loader = loader;
        this.path = path;
        this.online = online;
        this.thumbnail = thumbnail;
        setBackground(Presentation.shape(context, R.color.surface));
        setClipToOutline(true);
        image = new ImageView(context);
        if (!thumbnail) image.setId(R.id.league_photo);
        image.setScaleType(thumbnail ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(image, new LayoutParams(-1, -1));
        status = Presentation.label(context, context.getString(R.string.league_photo_loading), 14);
        status.setGravity(Gravity.CENTER);
        if (!thumbnail) status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        addView(status, new LayoutParams(-1, -2, Gravity.CENTER));
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (thumbnail) getViewTreeObserver().addOnPreDrawListener(checkVisibility);
        else load();
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(checkVisibility);
        binding++;
        if (pending != null) pending.cancel(true);
        super.onDetachedFromWindow();
    }

    private boolean loadWhenVisible() {
        if (getLocalVisibleRect(visible)) {
            getViewTreeObserver().removeOnPreDrawListener(checkVisibility);
            load();
        }
        return true;
    }

    private void load() {
        Bitmap cached = path == null ? null : loader.cache.get(path);
        if (cached != null || path == null) {
            show(cached);
            return;
        }
        int version = ++binding;
        pending = loader.worker.submit(() -> {
            Bitmap loaded = loader.download(path, !online);
            post(() -> {
                if (binding == version) show(loaded);
            });
        });
    }

    private void show(Bitmap bitmap) {
        if (bitmap == null) {
            status.setText(R.string.league_photo_unavailable);
        } else {
            image.setImageBitmap(bitmap);
            status.setVisibility(GONE);
        }
    }

    static final class Loader implements AutoCloseable {
        private final WebsiteClient website;
        private final int maxDimension;
        private final ExecutorService worker;
        private final LruCache<String, Bitmap> cache = new LruCache<>(12 * 1024 * 1024) {
            @Override protected int sizeOf(String path, Bitmap image) { return image.getAllocationByteCount(); }
        };

        Loader(WebsiteClient website, int maxDimension, int parallelism) {
            this.website = website;
            this.maxDimension = maxDimension;
            worker = Executors.newFixedThreadPool(parallelism);
        }

        private Bitmap download(String path, boolean cachedOnly) {
            try {
                byte[] bytes = website.image(path, cachedOnly);
                var bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                        || (long) bounds.outWidth * bounds.outHeight > 64_000_000) return null;
                bounds.inSampleSize = 1;
                while (Math.max(bounds.outWidth, bounds.outHeight) / bounds.inSampleSize > maxDimension) {
                    bounds.inSampleSize *= 2;
                }
                bounds.inJustDecodeBounds = false;
                Bitmap image = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                if (image != null) cache.put(path, image);
                return image;
            } catch (IOException failure) {
                return null;
            }
        }

        @Override public void close() {
            worker.shutdownNow();
        }
    }
}
