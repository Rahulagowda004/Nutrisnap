package com.goutham.nutrisnap.charts;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import com.goutham.nutrisnap.models.Models;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NutritionTrendChartView extends View {
    public enum Metric {
        CALORIES, PROTEIN, CARBS, FAT
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private List<Models.DayTotal> days = new ArrayList<>();
    private Metric metric = Metric.CALORIES;
    private int lineColor;

    public NutritionTrendChartView(Context context) {
        super(context);
        init();
    }

    public NutritionTrendChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public NutritionTrendChartView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paint.setStrokeWidth(dp(1));
        setMinimumHeight(Math.round(dp(176)));
    }

    public void setData(List<Models.DayTotal> days, Metric metric, int lineColor) {
        this.days = new ArrayList<>(days);
        this.metric = metric;
        this.lineColor = lineColor;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        float left = dp(48);
        float right = width - dp(12);
        float top = dp(12);
        float bottom = height - dp(30);
        if (right <= left || bottom <= top) return;

        double maxValue = 0;
        for (Models.DayTotal day : days) maxValue = Math.max(maxValue, value(day));
        double chartMax = maxValue > 0 ? maxValue * 1.15 : 1;

        paint.setColor(0xFFDCE6DF);
        paint.setStrokeWidth(dp(1));
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i <= 2; i++) {
            float y = top + (bottom - top) * i / 2f;
            canvas.drawLine(left, y, right, y, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextSize(sp(10));
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setColor(0xFF61736A);
            canvas.drawText(String.format(Locale.getDefault(), "%.0f", chartMax * (2 - i) / 2),
                    left - dp(6), y + dp(4), paint);
            paint.setColor(0xFFDCE6DF);
            paint.setStyle(Paint.Style.STROKE);
        }

        if (!days.isEmpty()) {
            Path line = new Path();
            float xSpan = right - left;
            float ySpan = bottom - top;
            for (int i = 0; i < days.size(); i++) {
                float x = days.size() == 1 ? left + xSpan / 2
                        : left + xSpan * i / (days.size() - 1);
                float y = bottom - (float) (value(days.get(i)) / chartMax * ySpan);
                if (i == 0) line.moveTo(x, y);
                else line.lineTo(x, y);
            }
            paint.setColor(lineColor);
            paint.setStrokeWidth(dp(2));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawPath(line, paint);

            paint.setStyle(Paint.Style.FILL);
            float pointRadius = dp(days.size() > 14 ? 1.5f : 2.5f);
            for (int i = 0; i < days.size(); i++) {
                float x = days.size() == 1 ? left + xSpan / 2
                        : left + xSpan * i / (days.size() - 1);
                float y = bottom - (float) (value(days.get(i)) / chartMax * ySpan);
                canvas.drawCircle(x, y, pointRadius, paint);
            }

            paint.setColor(0xFF61736A);
            paint.setTextSize(sp(10));
            paint.setTextAlign(Paint.Align.CENTER);
            int labelCount = Math.min(days.size(), 5);
            for (int i = 0; i < labelCount; i++) {
                int dayIndex = labelCount == 1 ? 0
                        : Math.round((days.size() - 1f) * i / (labelCount - 1f));
                String date = days.get(dayIndex).date;
                String label = date != null && date.length() >= 10 ? date.substring(5) : "";
                float x = days.size() == 1 ? left + xSpan / 2
                        : left + xSpan * dayIndex / (days.size() - 1);
                canvas.drawText(label, x, height - dp(8), paint);
            }
        }
    }

    private double value(Models.DayTotal day) {
        switch (metric) {
            case PROTEIN: return day.protein;
            case CARBS: return day.carbs;
            case FAT: return day.fat;
            default: return day.calories;
        }
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private float sp(float value) {
        return value * getResources().getDisplayMetrics().scaledDensity;
    }
}
