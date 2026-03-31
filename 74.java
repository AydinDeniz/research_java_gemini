import net.objecthunter.exp4j.Expression;
import net.objecthunter.exp4j.ExpressionBuilder;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

public class SiemensCalcApp {

    private static final String LOG_FILE = "calculation_audit.log";

    public static void main(String[] args) {
        SiemensCalcApp app = new SiemensCalcApp();

        // Example: Calculating Power (P = V * I)
        String formula = "voltage * current";
        Map<String, Double> variables = Map.of(
            "voltage", 230.0,
            "current", 15.5
        );

        double result = app.evaluateAndLog(formula, variables);
        System.out.println("Calculation Result: " + result);
    }

    public double evaluateAndLog(String expressionStr, Map<String, Double> variables) {
        try {
            // 1. Build the expression with the provided variables
            Expression e = new ExpressionBuilder(expressionStr)
                    .variables(variables.keySet())
                    .build()
                    .setVariables(variables);

            // 2. Evaluate the result
            double result = e.evaluate();

            // 3. Log the computation for audit purposes
            logComputation(expressionStr, variables, result);

            return result;
        } catch (Exception ex) {
            System.err.println("[ERROR] Invalid expression or missing variables: " + ex.getMessage());
            return Double.NaN;
        }
    }

    private void logComputation(String expr, Map<String, Double> vars, double result) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        
        try (FileWriter fw = new FileWriter(LOG_FILE, true);
             PrintWriter out = new PrintWriter(fw)) {
            
            out.printf("[%s] EXPR: %s | VARS: %s | RESULT: %.4f%n", 
                        timestamp, expr, vars.toString(), result);
            
        } catch (IOException e) {
            System.err.println("[ERROR] Failed to write to log file: " + e.getMessage());
        }
    }
}