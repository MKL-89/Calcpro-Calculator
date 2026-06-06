package com.example.calculator;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private EditText number1, number2;
    private TextView resultDisplay, expressionText, historyText;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences("CalcProPrefs", MODE_PRIVATE);
        boolean isDarkMode = prefs.getBoolean("darkMode", true);
        AppCompatDelegate.setDefaultNightMode(
                isDarkMode ? AppCompatDelegate.MODE_NIGHT_YES
                        : AppCompatDelegate.MODE_NIGHT_NO
        );

        setContentView(R.layout.activity_main);

        number1        = findViewById(R.id.number1);
        number2        = findViewById(R.id.number2);
        resultDisplay  = findViewById(R.id.resultDisplay);
        expressionText = findViewById(R.id.expressionText);
        historyText    = findViewById(R.id.historyText);
        MaterialSwitch darkModeSwitch = findViewById(R.id.darkModeSwitch);

        String savedHistory = prefs.getString("history", "");
        if (!savedHistory.isEmpty()) {
            historyText.setText(savedHistory);
        }

        darkModeSwitch.setChecked(isDarkMode);
        darkModeSwitch.setOnCheckedChangeListener((btn, isChecked) -> {
            prefs.edit().putBoolean("darkMode", isChecked).apply();
            AppCompatDelegate.setDefaultNightMode(
                    isChecked ? AppCompatDelegate.MODE_NIGHT_YES
                            : AppCompatDelegate.MODE_NIGHT_NO
            );
        });

        findViewById(R.id.btnAdd).setOnClickListener(v -> calculate("+"));
        findViewById(R.id.btnSubtract).setOnClickListener(v -> calculate("-"));
        findViewById(R.id.btnMultiply).setOnClickListener(v -> calculate("*"));
        findViewById(R.id.btnDivide).setOnClickListener(v -> calculate("/"));
        findViewById(R.id.btnSqrt).setOnClickListener(v -> scientific("sqrt"));
        findViewById(R.id.btnPercent).setOnClickListener(v -> scientific("percent"));
        findViewById(R.id.btnSquare).setOnClickListener(v -> scientific("square"));
        findViewById(R.id.btnClear).setOnClickListener(v -> clearAll());
        findViewById(R.id.btnClearHistory).setOnClickListener(v -> clearHistory());
    }

    private void calculate(String op) {
        String s1 = number1.getText().toString().trim();
        String s2 = number2.getText().toString().trim();

        if (s1.isEmpty() || s2.isEmpty()) {
            showError(getString(R.string.err_enter_numbers));
            return;
        }

        double n1, n2;
        try {
            n1 = Double.parseDouble(s1);
            n2 = Double.parseDouble(s2);
        } catch (NumberFormatException e) {
            showError(getString(R.string.err_invalid_number));
            return;
        }

        double result;
        String symbol;

        switch (op) {
            case "+":
                result = n1 + n2;
                symbol = "+";
                break;
            case "-":
                result = n1 - n2;
                symbol = "−";
                break;
            case "*":
                result = n1 * n2;
                symbol = "×";
                break;
            case "/":
                if (n2 == 0) {
                    showError(getString(R.string.err_divide_zero));
                    animateError();
                    return;
                }
                result = n1 / n2;
                symbol = "÷";
                break;
            default:
                return;
        }

        displayResult(fmt(n1) + " " + symbol + " " + fmt(n2), result);
    }

    private void scientific(String op) {
        String s1 = number1.getText().toString().trim();

        if (s1.isEmpty()) {
            showError(getString(R.string.err_enter_number));
            return;
        }

        double n1;
        try {
            n1 = Double.parseDouble(s1);
        } catch (NumberFormatException e) {
            showError(getString(R.string.err_invalid_number));
            return;
        }

        double result;
        String expr;

        switch (op) {
            case "sqrt":
                if (n1 < 0) {
                    showError(getString(R.string.err_sqrt_negative));
                    return;
                }
                result = Math.sqrt(n1);
                expr = "sqrt(" + fmt(n1) + ")";
                break;
            case "percent":
                result = n1 / 100.0;
                expr = fmt(n1) + "%";
                break;
            case "square":
                result = n1 * n1;
                expr = fmt(n1) + "^2";
                break;
            default:
                return;
        }

        displayResult(expr, result);
    }

    private void displayResult(String expr, double result) {
        String res;
        if (result == Math.floor(result) && !Double.isInfinite(result)
                && Math.abs(result) < 1e15) {
            res = String.valueOf((long) result);
        } else {
            res = String.format(Locale.getDefault(), "%.8f", result)
                    .replaceAll("0+$", "")
                    .replaceAll("\\.$", "");
        }

        expressionText.setText(getString(R.string.expression_equals, expr));
        resultDisplay.setText(res);
        animateResult();
        addHistory(getString(R.string.history_entry_format, expr, res));
    }

    private void addHistory(String entry) {
        String cur = historyText.getText().toString();
        String newH;

        if (cur.equals(getString(R.string.no_history))) {
            newH = entry;
        } else {
            newH = entry + "\n" + cur;
        }

        String[] lines = newH.split("\n");
        if (lines.length > 20) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 20; i++) {
                if (i > 0) sb.append("\n");
                sb.append(lines[i]);
            }
            newH = sb.toString();
        }

        historyText.setText(newH);
        prefs.edit().putString("history", newH).apply();
    }

    private void clearAll() {
        number1.setText("");
        number2.setText("");
        resultDisplay.setText("0");
        expressionText.setText("");

        ObjectAnimator fade = ObjectAnimator.ofFloat(
                resultDisplay, "alpha", 1f, 0.3f, 1f);
        fade.setDuration(300);
        fade.start();
    }

    private void clearHistory() {
        historyText.setText(getString(R.string.no_history));
        prefs.edit().remove("history").apply();
        Toast.makeText(this, R.string.history_cleared, Toast.LENGTH_SHORT).show();
    }

    private void showError(String msg) {
        resultDisplay.setText(R.string.error);
        expressionText.setText(msg);
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private void animateResult() {
        ObjectAnimator sx = ObjectAnimator.ofFloat(
                resultDisplay, "scaleX", 0.8f, 1f);
        ObjectAnimator sy = ObjectAnimator.ofFloat(
                resultDisplay, "scaleY", 0.8f, 1f);
        sx.setDuration(300);
        sy.setDuration(300);
        sx.setInterpolator(new OvershootInterpolator());
        sy.setInterpolator(new OvershootInterpolator());
        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy);
        set.start();
    }

    private void animateError() {
        ObjectAnimator shake = ObjectAnimator.ofFloat(
                resultDisplay, "translationX",
                0f, -20f, 20f, -15f, 15f, 0f);
        shake.setDuration(400);
        shake.start();
    }

    private String fmt(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v) && Math.abs(v) < 1e15) {
            return String.valueOf((long) v);
        }
        return String.format(Locale.getDefault(), "%.4f", v)
                .replaceAll("0+$", "")
                .replaceAll("\\.$", "");
    }
}