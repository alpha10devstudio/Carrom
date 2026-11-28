package com.carrom.aimhelper.state;

import android.content.Context;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;
import android.view.WindowMetrics;

public final class ScreenMetricsHelper {

    private ScreenMetricsHelper() {
    }

    public static Point getRealScreenSize(Context context) {
        WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if (wm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowMetrics metrics = wm.getMaximumWindowMetrics();
                Rect bounds = metrics.getBounds();
                return new Point(bounds.width(), bounds.height());
            } else {
                Display display = wm.getDefaultDisplay();
                if (display != null) {
                    Point out = new Point();
                    display.getRealSize(out);
                    return out;
                }
            }
        }
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        return new Point(dm.widthPixels, dm.heightPixels);
    }
}
