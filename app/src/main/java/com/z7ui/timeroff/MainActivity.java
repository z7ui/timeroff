package com.z7ui.timeroff;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 纯展示页：没有开关、没有权限、没有任何 hook 逻辑。
 * 启停由 LSPosed 管理器控制。
 */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final float density = getResources().getDisplayMetrics().density;
        final int padding = (int) (24 * density);

        TextView text = new TextView(this);
        text.setText(R.string.main_text);
        text.setTextSize(15);
        text.setLineSpacing(0f, 1.15f);
        text.setPadding(padding + 32, padding + 32, padding + 32, padding + 32);
        text.setTextIsSelectable(true);

        ScrollView root = new ScrollView(this);
        root.addView(text);
        root.setOnApplyWindowInsetsListener((View v, WindowInsets insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        setContentView(root);
    }
}
