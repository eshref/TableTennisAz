package az.tabletennis;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

/** The fixed-size poster uses the same copy and palette as the season cover. */
record SinglesSeasonPoster(String name, String season, String singles, String doubles, Highlight highlight) {
    private static final int WIDTH = 720;
    private static final int HEIGHT = 1280;
    private static final int INSET = 48;
    private static final int BODY_WIDTH = WIDTH - 2 * INSET;

    record Highlight(String title, String details) {
        String text() { return title + "\n" + details; }
    }

    String description(Context context) {
        String summary = String.join("\n", name, season, singles, doubles, context.getString(R.string.season_record_key));
        return highlight == null ? summary : summary + "\n" + highlight.text();
    }

    Bitmap render(Context context, Bitmap photo) {
        Bitmap image = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        int white = context.getColor(R.color.season_on_poster);
        int muted = context.getColor(R.color.season_on_poster_muted);
        int accent = context.getColor(R.color.season_accent);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(WIDTH, 0, 0, HEIGHT, context.getColor(R.color.season_poster_light),
                context.getColor(R.color.season_poster), Shader.TileMode.CLAMP));
        canvas.drawPaint(paint);
        paint.setShader(null);
        paint.setColor(0x2696D6AB);
        paint.setStrokeWidth(2);
        for (int y = 0; y < HEIGHT + 430; y += 85) canvas.drawLine(0, y, WIDTH, y - 430, paint);

        drawText(canvas, context.getString(R.string.app_name), INSET, 48, BODY_WIDTH, 48, 28, white, true);
        drawPortrait(context, canvas, paint, photo, accent);
        drawText(canvas, season, INSET, 334, BODY_WIDTH, 50, 35, accent, true);
        drawText(canvas, name, INSET, 392, BODY_WIDTH, 102, 62, white, true);

        paint.setColor(context.getColor(R.color.season_outline));
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawRoundRect(INSET, 512, WIDTH - INSET, 756, 20, 20, paint);
        canvas.drawLine(WIDTH / 2f, 512, WIDTH / 2f, 756, paint);
        drawRecord(canvas, singles, INSET + 28, muted, accent);
        drawRecord(canvas, doubles, WIDTH / 2 + 28, muted, accent);
        drawText(canvas, context.getString(R.string.season_record_key), INSET, 776, BODY_WIDTH, 48, 28, muted, false);

        if (highlight != null) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(context.getColor(R.color.season_highlight_surface));
            canvas.drawRoundRect(INSET, 860, WIDTH - INSET, 1188, 20, 20, paint);
            int left = INSET + 28;
            int width = BODY_WIDTH - 56;
            drawText(canvas, context.getString(R.string.season_share_highlight), left, 890, width, 43, 29, accent, true);
            drawText(canvas, highlight.title(), left, 946, width, 52, 42, white, true);
            drawText(canvas, highlight.details(), left, 1010, width, 145, 34, muted, false);
        }
        return image;
    }

    private void drawPortrait(Context context, Canvas canvas, Paint paint, Bitmap photo, int accent) {
        paint.setColor(accent);
        canvas.drawCircle(133, 220, 85, paint);
        PlayerPortraitView portrait = new PlayerPortraitView(context);
        if (photo == null) portrait.setImageResource(R.drawable.ic_person);
        else portrait.setImageBitmap(photo);
        portrait.layout(0, 0, 162, 162);
        canvas.save();
        canvas.translate(52, 139);
        portrait.draw(canvas);
        canvas.restore();
    }

    private void drawRecord(Canvas canvas, String record, int x, int muted, int accent) {
        String[] lines = record.split("\n", 2);
        int width = BODY_WIDTH / 2 - 56;
        drawText(canvas, lines[0], x, 550, width, 48, 33, muted, true);
        drawText(canvas, lines[1], x, 615, width, 110, 94, accent, true);
    }

    private void drawText(Canvas canvas, String text, int x, int y, int width, int height, int size, int color,
                          boolean bold) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        paint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        StaticLayout layout;
        do {
            paint.setTextSize(size);
            layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                    .setIncludePad(false).setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY).build();
            size -= 2;
        } while (layout.getHeight() > height && size >= 2);
        canvas.save();
        canvas.translate(x, y);
        layout.draw(canvas);
        canvas.restore();
    }
}
