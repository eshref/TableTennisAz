package az.tabletennis;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class SinglesSeasonShare {
    private static final String MIME_TYPE = "image/png";
    private static final String DIRECTORY = "season-posters";

    static void preview(Activity activity, SinglesSeasonPoster poster, Bitmap portrait, long playerId, int year) {
        Bitmap bitmap = poster.render(activity, portrait);
        ImageView image = new ImageView(activity);
        image.setId(R.id.season_share_image);
        image.setImageBitmap(bitmap);
        image.setContentDescription(poster.description(activity));
        image.setAdjustViewBounds(true);
        int maxWidth = Math.round(340 * activity.getResources().getDisplayMetrics().density);
        image.setMaxWidth(maxWidth);
        FrameLayout frame = new FrameLayout(activity);
        frame.addView(image, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(frame);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.season_share_preview)
                .setView(scroll)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.season_share, null)
                .show();
        var share = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        share.setOnClickListener(view -> {
            share.setEnabled(false);
            Context context = activity.getApplicationContext();
            String filename = "movsum-" + playerId + "-" + year;
            CompletableFuture.supplyAsync(() -> createChooser(context, filename, bitmap)).whenComplete((intent, failure) ->
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) return;
                        share.setEnabled(true);
                        if (failure == null) {
                            try {
                                activity.startActivity(intent);
                                dialog.dismiss();
                                return;
                            } catch (ActivityNotFoundException ignored) {
                                // Keep the preview open so the player can retry.
                            }
                        }
                        Toast.makeText(activity, R.string.season_share_failure, Toast.LENGTH_LONG).show();
                    }));
        });
    }

    private static Intent createChooser(Context context, String filename, Bitmap bitmap) {
        File directory = new File(context.getCacheDir(), DIRECTORY);
        try {
            if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory())
                throw new IOException("Cannot create the poster directory");
            long expired = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1);
            File[] oldPosters = directory.listFiles(file -> file.lastModified() < expired);
            if (oldPosters != null) for (File oldPoster : oldPosters) removePoster(oldPoster);
            File shareDirectory = Files.createTempDirectory(directory.toPath(), "poster-").toFile();
            File file = new File(shareDirectory, filename + ".png");
            try (var output = new FileOutputStream(file)) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                    throw new IOException("Cannot encode the poster");
            } catch (IOException failure) {
                removePoster(shareDirectory);
                throw failure;
            }
            var uri = FileProvider.getUriForFile(context, context.getPackageName() + "." + DIRECTORY, file);
            Intent send = new Intent(Intent.ACTION_SEND).setType(MIME_TYPE)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newUri(context.getContentResolver(), filename, uri));
            return Intent.createChooser(send, null);
        } catch (IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }

    private static void removePoster(File shareDirectory) {
        File[] files = shareDirectory.listFiles();
        if (files != null) for (File file : files) file.delete();
        shareDirectory.delete();
    }
}
