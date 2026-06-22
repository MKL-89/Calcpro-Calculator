package com.example.calculator;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.animation.OvershootInterpolator;
import android.content.Context;
import android.os.Vibrator;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Intent;
import android.speech.RecognizerIntent;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import java.util.ArrayList;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextView resultDisplay, expressionText, historyText;
    private SharedPreferences prefs;

    private final ActivityResultLauncher<Intent> voiceLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> matches = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                    if (matches != null && !matches.isEmpty()) {
                        processVoiceInput(matches.get(0));
                    }
                }
            }
    );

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

        findViewById(R.id.btnVoice).setOnClickListener(v -> startVoiceInput());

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
        findViewById(R.id.btnSin).setOnClickListener(v -> onScientificClick("sin"));
        findViewById(R.id.btnCos).setOnClickListener(v -> onScientificClick("cos"));
        findViewById(R.id.btnTan).setOnClickListener(v -> onScientificClick("tan"));
        findViewById(R.id.btnLog).setOnClickListener(v -> onScientificClick("log"));
        
        findViewById(R.id.btnEqual).setOnClickListener(v -> calculateResult());
        findViewById(R.id.btnClear).setOnClickListener(v -> clearAll());
        findViewById(R.id.btnClearHistory).setOnClickListener(v -> clearHistory());
        
        findViewById(R.id.btnBackspace).setOnClickListener(v -> onBackspaceClick());
        
        resultDisplay.setOnClickListener(v -> copyToClipboard());

        animateButtonsIn();
    }

    private void animateButtonsIn() {
        GridLayout grid = findViewById(R.id.buttonsGrid);
        for (int i = 0; i < grid.getChildCount(); i++) {
            View v = grid.getChildAt(i);
            v.setScaleX(0f);
            v.setScaleY(0f);
            v.setAlpha(0f);
            v.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(400)
                    .setStartDelay(i * 15L)
                    .setInterpolator(new OvershootInterpolator())
                    .start();
        }
    }

    private void onNumberClick(String num) {
        vibrate();
        if (isResultDisplayed) {
            currentExpression = "";
            isResultDisplayed = false;
        }
        
        if (num.equals(".") && currentExpression.endsWith(".")) return;
        
        currentExpression += num;
        expressionText.setText(currentExpression);
    }

    private void onOperatorClick(String op) {
        vibrate();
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
        vibrate();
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
            case "sin":
                result = Math.sin(Math.toRadians(val));
                expr = "sin(" + fmt(val) + "°)";
                break;
            case "cos":
                result = Math.cos(Math.toRadians(val));
                expr = "cos(" + fmt(val) + "°)";
                break;
            case "tan":
                result = Math.tan(Math.toRadians(val));
                expr = "tan(" + fmt(val) + "°)";
                break;
            case "log":
                if (val <= 0) {
                    showError("Invalid log input");
                    return;
                }
                result = Math.log10(val);
                expr = "log(" + fmt(val) + ")";
                break;
            default: return;
        }

        displayFinalResult(expr, result);
    }

    private void onBackspaceClick() {
        vibrate();
        if (currentExpression.length() > 0) {
            currentExpression = currentExpression.substring(0, currentExpression.length() - 1);
            if (currentExpression.isEmpty()) {
                expressionText.setText("");
            } else {
                expressionText.setText(currentExpression);
            }
        }
    }

    private void copyToClipboard() {
        vibrate();
        String text = resultDisplay.getText().toString();
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("Calculator Result", text);
        clipboard.setPrimaryClip(clip);
        Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show();
    }

    private void vibrate() {
        resultDisplay.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    private void startVoiceInput() {
        vibrate();
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Say something like '25 plus 40'");
        try {
            voiceLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Voice input not supported", Toast.LENGTH_SHORT).show();
        }
    }

    private void processVoiceInput(String query) {
        query = query.toLowerCase()
                .replace("plus", "+")
                .replace("minus", "-")
                .replace("multiplied by", "*")
                .replace("times", "*")
                .replace("divided by", "/")
                .replace("divide by", "/")
                .replace("x", "*");
        
        // Remove spaces and keep only numbers and operators
        String cleaned = query.replaceAll("\\s+", "");
        currentExpression = cleaned;
        expressionText.setText(currentExpression);
        
        // If it looks like a complete expression, maybe calculate it?
        // For now just let the user see it and press equals.
    }

    private void calculateResult() {
        vibrate();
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
        vibrate();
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
