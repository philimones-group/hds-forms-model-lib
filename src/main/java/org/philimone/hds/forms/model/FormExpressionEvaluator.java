package org.philimone.hds.forms.model;


import org.apache.commons.jexl3.*;
import org.philimone.hds.forms.model.listeners.ExternalMethodCallListener;
import org.philimone.hds.forms.model.enums.ColumnType;

import mz.betainteractive.utilities.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handles the translation and evaluation of ODK-style expressions using JEXL.
 * Decoupled from the View hierarchy.
 */
public class FormExpressionEvaluator {

    private JexlEngine jexlEngine;
    private ExternalMethodCallListener methodCallListener;

    public FormExpressionEvaluator(ExternalMethodCallListener methodCallListener) {
        // Use non-lenient arithmetic to ensure operations with null return null/error instead of defaulting to 0/empty
        // We set strict to true via JexlBuilder to throw exceptions on null operands
        this.jexlEngine = new JexlBuilder().strict(true).arithmetic(new JexlArithmetic(false)).create();
        this.methodCallListener = methodCallListener;
    }

    public Object evaluate(String expression, ColumnModel contextModel) {
        if (StringUtil.isBlank(expression)) return null;

        String translated = translateExpression(expression, contextModel);
        translated = translateMethodCalls(translated);

        try {
            JexlExpression jexlExpr = jexlEngine.createExpression(translated);
            JexlContext jexlContext = new MapContext();
            return jexlExpr.evaluate(jexlContext);
        } catch (Exception e) {
            System.err.println("FormExpressionEvaluator: Error evaluating: " + translated + " on " + contextModel.getName() + "(" + contextModel.getValue() + ") = " + translated);
            return null;
        }
    }

    private String translateExpression(String expression, ColumnModel contextModel) {
        ColumnModel parent = contextModel; //start with the current field
        
        while (parent != null) {
            String name = parent.getName();
            // Matching existing logic: if not displayable, value is empty
            String value = parent.isDisplayable() ? parent.getValue() : "";
            if (value == null) value = "";

            // Use the variable's actual type for quoting, not the context field's type
            expression = expression.replaceAll("\\$\\{" + name + "\\}", quote(value, parent.getType()));
            
            parent = parent.getPreviousModel();
        }

        // Standard operator replacements from original ColumnView
        expression = expression.replaceAll("(?i)\\band\\b", "&&");
        expression = expression.replaceAll("(?i)\\bor\\b", "||");
        expression = expression.replaceAll("(?<![<>=!])=(?![=])", "==");
        expression = expression.replaceAll("<>", "!=");
        
        return expression;
    }

    private String translateMethodCalls(String expression) {
        List<String> methodCalls = getExpressionCalls(expression);

        for (String methodCall : methodCalls) {
            String[] methodArgs = getMethodArgs(methodCall);
            if (methodCallListener != null) {
                String result = methodCallListener.onCallMethod(methodCall, methodArgs);
                expression = expression.replace("call:" + methodCall, result != null ? result : "");
            }
        }

        return expression;
    }

    private List<String> getExpressionCalls(String expression) {
        List<String> list = new ArrayList<>();
        String callRegex = "call:(.*?)\\)";
        Pattern pattern = Pattern.compile(callRegex);
        Matcher matcher = pattern.matcher(expression);
        while (matcher.find()) {
            list.add(matcher.group(1) + ")");
        }
        return list;
    }

    private String[] getMethodArgs(String methodCall) {
        int start = methodCall.indexOf('(');
        int end = methodCall.lastIndexOf(')');
        if (start == -1 || end == -1 || start > end) {
            return new String[0];
        }

        String argsPart = methodCall.substring(start + 1, end).trim();
        if (argsPart.isEmpty()) {
            return new String[0];
        }

        // Split on commas that are NOT inside single or double quotes
        String[] rawTokens = argsPart.split(",(?=(?:[^'\"]*(['\"])[^'\"]*\\1)*[^'\"]*$)");

        List<String> result = new ArrayList<>();
        for (String token : rawTokens) {
            String t = token.trim();

            if (t.equals("null")) {
                result.add(null);
            } else if (isQuoted(t, '\'') || isQuoted(t, '"')) {
                result.add(t.substring(1, t.length() - 1));
            } else {
                result.add(t);
            }
        }

        return result.toArray(new String[0]);

    }

    private static boolean isQuoted(String s, char quoteChar) {
        return s.length() >= 2 && s.charAt(0) == quoteChar && s.charAt(s.length() - 1) == quoteChar;
    }

    private String quote(String value, ColumnType type) {
        if (StringUtil.isBlank(value)) return "null";

        if (type == ColumnType.INTEGER || type == ColumnType.DECIMAL) {
            return value;
        } else {
            return "'" + value + "'";
        }
    }
}
