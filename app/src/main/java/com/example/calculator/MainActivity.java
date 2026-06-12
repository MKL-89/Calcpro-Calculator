package com.example.calculator;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextView resultDisplay, expressionText, historyText;
    private SharedPreferences prefs;

    private String currentExpression = "";
    private String lastOperator = "";
    private double firstOperand = Double.NaN;
    private boolean isResultDisplayed = false;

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

        // Number buttons
        int[] numIds = {R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4, 
                        R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9};
        for (int id : numIds) {
            findViewById(id).setOnClickListener(v -> onNumberClick(((Button) v).getText().toString()));
        }

        findViewById(R.id.btnDot).setOnClickListener(v -> onNumberClick("."));

        // Operators
        findViewById(R.id.btnAdd).setOnClickListener(v -> onOperatorClick("+"));
        findViewById(R.id.btnSubtract).setOnClickListener(v -> onOperatorClick("-"));
        findViewById(R.id.btnMultiply).setOnClickListener(v -> onOperatorClick("*"));
        findViewById(R.id.btnDivide).setOnClickListener(v -> onOperatorClick("/"));

        // Special
        findViewById(R.id.btnSqrt).setOnClickListener(v -> onScientificClick("sqrt"));
        findViewById(R.id.btnPercent).setOnClickListener(v -> onScientificClick("percent"));
        findViewById(R.id.btnSquare).setOnClickListener(v -> onScientificClick("square"));
        
        findViewById(R.id.btnEqual).setOnClickListener(v -> calculateResult());
        findViewById(R.id.btnClear).setOnClickListener(v -> clearAll());
        findViewById(R.id.btnClearHistory).setOnClickListener(v -> clearHistory());
    }

    private void onNumberClick(String num) {
        if (isResultDisplayed) {
            currentExpression = "";
            isResultDisplayed = false;
        }
        
        if (num.equals(".") && currentExpression.endsWith(".")) return;
        
        currentExpression += num;
        expressionText.setText(currentExpression);
    }

    private void onOperatorClick(String op) {
        if (currentExpression.isEmpty()) return;
        
        if (!lastOperator.isEmpty()) {
            calculateResult();
        }
        
        firstOperand = Double.parseDouble(currentExpression);
        lastOperator = op;
        currentExpression += " " + getSymbol(op) + " ";
        expressionText.setText(currentExpression);
        currentExpression = ""; // Clear current so next numbers start fresh
    }

    private void onScientificClick(String op) {
        String input = currentExpression.isEmpty() ? resultDisplay.getText().toString() : currentExpression;
        if (input.isEmpty() || input.equals("0")) return;

        double val;
        try {
            val = Double.parseDouble(input);
        } catch (NumberFormatException e) { return; }

        double result;
        String expr;

        switch (op) {
            case "sqrt":
                if (val < 0) {
                    showError(getString(R.string.err_sqrt_negative));
                    return;
                }
                result = Math.sqrt(val);
                expr = "sqrt(" + fmt(val) + ")";
                break;
            case "percent":
                result = val / 100.0;
                expr = fmt(val) + "%";
                break;
            case "square":
                result = val * val;
                expr = fmt(val) + "²";
                break;
            default: return;
        }

        displayFinalResult(expr, result);
    }

    private void calculateResult() {
        if (Double.isNaN(firstOperand) || lastOperator.isEmpty() || currentExpression.isEmpty()) return;

        double secondOperand = Double.parseDouble(currentExpression);
        double result = 0;
        
        switch (lastOperator) {
            case "+": result = firstOperand + secondOperand; break;
            case "-": result = firstOperand - secondOperand; break;
            case "*": result = firstOperand * secondOperand; break;
            case "/":
                if (secondOperand == 0) {
                    showError(getString(R.string.err_divide_zero));
                    animateError();
                    return;
                }
                result = firstOperand / secondOperand;
                break;
        }

        String fullExpr = fmt(firstOperand) + " " + getSymbol(lastOperator) + " " + fmt(secondOperand);
        displayFinalResult(fullExpr, result);
        
        firstOperand = Double.NaN;
        lastOperator = "";
    }

    private void displayFinalResult(String expr, double result) {
        String res = fmt(result);
        resultDisplay.setText(res);
        expressionText.setText(getString(R.string.expression_equals, expr));
        
        animateResult();
        addHistory(getString(R.string.history_entry_format, expr, res));
        
        currentExpression = res;
        isResultDisplayed = true;
    }

    private String getSymbol(String op) {
        switch (op) {
            case "+": return "+";
            case "-": return "−";
            case "*": return "×";
            case "/": return "÷";
            default: return op;
        }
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
        currentExpression = "";
        lastOperator = "";
        firstOperand = Double.NaN;
        isResultDisplayed = false;
        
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
        if (Double.isNaN(v)) return "0";
        if (v == Math.floor(v) && !Double.isInfinite(v) && Math.abs(v) < 1e15) {
            return String.valueOf((long) v);
        }
        return String.format(Locale.getDefault(), "%.8f", v)
                .replaceAll("0+$", "")
                .replaceAll("\\.$", "");
    }
}
