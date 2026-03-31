import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

// --- 1. TokenType & Token (Lexical Analysis) ---

/**
 * Defines the types of tokens recognized by the lexer.
 */
enum TokenType {
    // Keywords
    VAR, IF, ELSE, WHILE, PRINT,

    // Operators
    ASSIGN, PLUS, MINUS, MULTIPLY, DIVIDE,
    LPAREN, RPAREN, // Parentheses

    // Literals
    INTEGER_LITERAL,

    // Identifiers
    IDENTIFIER,

    // End of File
    EOF,

    // Unknown token type for error handling
    UNKNOWN
}

/**
 * Represents a single token found during lexical analysis.
 */
class Token {
    final TokenType type;
    final String lexeme; // The raw text of the token
    final Object literal; // The parsed value for literals (e.g., Integer for INTEGER_LITERAL)
    final int line;
    final int column; // Starting column of the token

    public Token(TokenType type, String lexeme, Object literal, int line, int column) {
        this.type = type;
        this.lexeme = lexeme;
        this.literal = literal;
        this.line = line;
        this.column = column;
    }

    @Override
    public String toString() {
        return "Token{" +
               "type=" + type +
               ", lexeme='" + lexeme + '\'' +
               (literal != null ? ", literal=" + literal : "") +
               ", line=" + line +
               ", column=" + column +
               '}';
    }
}

// --- 2. Lexer (Lexical Analysis) ---

/**
 * Converts a string of source code into a list of tokens.
 */
class Lexer {
    private final String source;
    private final List<Token> tokens;
    private int start = 0;   // Start of current lexeme
    private int current = 0; // Current position in source
    private int line = 1;    // Current line number
    private int column = 1;  // Current column number

    private static final Map<String, TokenType> keywords;

    static {
        keywords = new HashMap<>();
        keywords.put("VAR", TokenType.VAR);
        keywords.put("IF", TokenType.IF);
        keywords.put("ELSE", TokenType.ELSE);
        keywords.put("WHILE", TokenType.WHILE);
        keywords.put("PRINT", TokenType.PRINT);
    }

    public Lexer(String source) {
        this.source = source;
        this.tokens = new ArrayList<>();
    }

    public List<Token> scanTokens() {
        while (!isAtEnd()) {
            start = current;
            scanToken();
        }

        tokens.add(new Token(TokenType.EOF, "", null, line, column));
        return tokens;
    }

    private void scanToken() {
        char c = advance();
        switch (c) {
            case '(': addToken(TokenType.LPAREN); break;
            case ')': addToken(TokenType.RPAREN); break;
            case '+': addToken(TokenType.PLUS); break;
            case '-': addToken(TokenType.MINUS); break;
            case '*': addToken(TokenType.MULTIPLY); break;
            case '/': addToken(TokenType.DIVIDE); break;
            case '=': addToken(TokenType.ASSIGN); break;

            case ' ':
            case '\r':
            case '\t':
                // Ignore whitespace.
                break;
            case '\n':
                line++;
                column = 1; // Reset column for new line
                break;

            default:
                if (isDigit(c)) {
                    number();
                } else if (isAlpha(c)) {
                    identifier();
                } else {
                    System.err.println("Lexer Error: Unexpected character '" + c + "' at line " + line + ", column " + column);
                    // For simplicity, we add an UNKNOWN token and continue, but a real lexer might recover or stop.
                    addToken(TokenType.UNKNOWN);
                }
                break;
        }
    }

    private void identifier() {
        while (isAlphaNumeric(peek())) advance();

        String text = source.substring(start, current);
        // Check if the identifier is a keyword
        TokenType type = keywords.getOrDefault(text.toUpperCase(), TokenType.IDENTIFIER);
        addToken(type);
    }

    private void number() {
        while (isDigit(peek())) advance();

        try {
            int value = Integer.parseInt(source.substring(start, current));
            addToken(TokenType.INTEGER_LITERAL, value);
        } catch (NumberFormatException e) {
            System.err.println("Lexer Error: Invalid number format at line " + line + ", column " + column);
            addToken(TokenType.UNKNOWN);
        }
    }

    private boolean isAlpha(char c) {
        return (c >= 'a' && c <= 'z') ||
               (c >= 'A' && c <= 'Z') ||
               c == '_';
    }

    private boolean isAlphaNumeric(char c) {
        return isAlpha(c) || isDigit(c);
    }

    private boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private boolean isAtEnd() {
        return current >= source.length();
    }

    private char advance() {
        if (current < source.length()) {
            column++; // Increment column for the character just consumed
            return source.charAt(current++);
        }
        return '\0'; // Null character to signify end of input
    }

    private char peek() {
        if (isAtEnd()) return '\0';
        return source.charAt(current);
    }

    private void addToken(TokenType type) {
        addToken(type, null);
    }

    private void addToken(TokenType type, Object literal) {
        String lexeme = source.substring(start, current);
        // Calculate the starting column of the lexeme
        int startColumn = column - lexeme.length();
        tokens.add(new Token(type, lexeme, literal, line, startColumn));
    }
}

// --- 3. ASTNode & Subclasses (Parsing) ---

/**
 * Base interface for all nodes in the Abstract Syntax Tree (AST).
 * Uses the Visitor pattern for traversal.
 */
interface ASTNode {
    <T> T accept(ASTVisitor<T> visitor);
}

/**
 * Represents the root of the AST, containing a list of statements.
 */
class ProgramNode implements ASTNode {
    final List<StatementNode> statements;

    public ProgramNode(List<StatementNode> statements) {
        this.statements = statements;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitProgramNode(this);
    }
}

/**
 * Base interface for all statement nodes.
 */
interface StatementNode extends ASTNode {}

/**
 * Represents a variable declaration (e.g., `VAR x`).
 */
class VarDeclNode implements StatementNode {
    final Token identifier; // The token for the variable name

    public VarDeclNode(Token identifier) {
        this.identifier = identifier;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitVarDeclNode(this);
    }
}

/**
 * Represents an assignment statement (e.g., `x = 10`).
 */
class AssignmentNode implements StatementNode {
    final Token identifier; // The token for the variable name
    final ExpressionNode value; // The expression whose result is assigned

    public AssignmentNode(Token identifier, ExpressionNode value) {
        this.identifier = identifier;
        this.value = value;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitAssignmentNode(this);
    }
}

/**
 * Represents an IF-ELSE statement (e.g., `IF (x > 0) PRINT x ELSE PRINT 0`).
 */
class IfNode implements StatementNode {
    final ExpressionNode condition;
    final StatementNode thenBranch;
    final StatementNode elseBranch; // Can be null if no ELSE part

    public IfNode(ExpressionNode condition, StatementNode thenBranch, StatementNode elseBranch) {
        this.condition = condition;
        this.thenBranch = thenBranch;
        this.elseBranch = elseBranch;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitIfNode(this);
    }
}

/**
 * Represents a WHILE loop statement (e.g., `WHILE (x > 0) x = x - 1`).
 */
class WhileNode implements StatementNode {
    final ExpressionNode condition;
    final StatementNode body; // The statement to execute in the loop

    public WhileNode(ExpressionNode condition, StatementNode body) {
        this.condition = condition;
        this.body = body;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitWhileNode(this);
    }
}

/**
 * Represents a PRINT statement (e.g., `PRINT x + 1`).
 */
class PrintNode implements StatementNode {
    final ExpressionNode expression; // The expression whose value is to be printed

    public PrintNode(ExpressionNode expression) {
        this.expression = expression;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitPrintNode(this);
    }
}

/**
 * Base interface for all expression nodes.
 */
interface ExpressionNode extends ASTNode {}

/**
 * Represents a binary operation (e.g., `1 + 2`, `x * y`).
 */
class BinaryOpNode implements ExpressionNode {
    final ExpressionNode left;
    final Token operator; // The token representing the operator (e.g., PLUS, MULTIPLY)
    final ExpressionNode right;

    public BinaryOpNode(ExpressionNode left, Token operator, ExpressionNode right) {
        this.left = left;
        this.operator = operator;
        this.right = right;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitBinaryOpNode(this);
    }
}

/**
 * Represents an integer literal (e.g., `123`).
 */
class LiteralNode implements ExpressionNode {
    final Object value; // The integer value

    public LiteralNode(Object value) {
        this.value = value;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitLiteralNode(this);
    }
}

/**
 * Represents an identifier (e.g., `x`, `myVar`).
 */
class IdentifierNode implements ExpressionNode {
    final Token identifier; // The token for the identifier name

    public IdentifierNode(Token identifier) {
        this.identifier = identifier;
    }

    @Override
    public <T> T accept(ASTVisitor<T> visitor) {
        return visitor.visitIdentifierNode(this);
    }
}

// --- 4. Parser (Parsing) ---

/**
 * Builds an Abstract Syntax Tree (AST) from a list of tokens.
 */
class Parser {
    private final List<Token> tokens;
    private int current = 0; // Current position in the token list

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    /**
     * Entry point for parsing. Parses the entire program.
     * @return The root ProgramNode of the AST.
     */
    public ProgramNode parse() {
        List<StatementNode> statements = new ArrayList<>();
        while (!isAtEnd()) {
            statements.add(statement());
        }
        return new ProgramNode(statements);
    }

    // Parses a single statement
    private StatementNode statement() {
        if (match(TokenType.VAR)) return varDeclaration();
        if (match(TokenType.IF)) return ifStatement();
        if (match(TokenType.WHILE)) return whileStatement();
        if (match(TokenType.PRINT)) return printStatement();
        return assignmentStatement(); // If it's not a keyword statement, assume it's an assignment
    }

    // Parses a variable declaration: VAR identifier
    private VarDeclNode varDeclaration() {
        Token identifier = consume(TokenType.IDENTIFIER, "Expect variable name after 'VAR'.");
        return new VarDeclNode(identifier);
    }

    // Parses an assignment statement: identifier = expression
    private AssignmentNode assignmentStatement() {
        Token identifier = consume(TokenType.IDENTIFIER, "Expect variable name for assignment.");
        consume(TokenType.ASSIGN, "Expect '=' after variable name.");
        ExpressionNode value = expression();
        return new AssignmentNode(identifier, value);
    }

    // Parses an IF statement: IF (condition) thenBranch [ELSE elseBranch]
    private IfNode ifStatement() {
        consume(TokenType.LPAREN, "Expect '(' after 'IF'.");
        ExpressionNode condition = expression();
        consume(TokenType.RPAREN, "Expect ')' after IF condition.");

        StatementNode thenBranch = statement(); // Assumes single statement for simplicity
        StatementNode elseBranch = null;
        if (match(TokenType.ELSE)) {
            elseBranch = statement();
        }
        return new IfNode(condition, thenBranch, elseBranch);
    }

    // Parses a WHILE statement: WHILE (condition) body
    private WhileNode whileStatement() {
        consume(TokenType.LPAREN, "Expect '(' after 'WHILE'.");
        ExpressionNode condition = expression();
        consume(TokenType.RPAREN, "Expect ')' after WHILE condition.");

        StatementNode body = statement(); // Assumes single statement for simplicity
        return new WhileNode(condition, body);
    }

    // Parses a PRINT statement: PRINT expression
    private PrintNode printStatement() {
        ExpressionNode expression = expression();
        return new PrintNode(expression);
    }

    // Parses an expression, handling operator precedence (multiplication/division before addition/subtraction)
    private ExpressionNode expression() {
        return addition();
    }

    private ExpressionNode addition() {
        ExpressionNode expr = multiplication();

        while (match(TokenType.PLUS, TokenType.MINUS)) {
            Token operator = previous();
            ExpressionNode right = multiplication();
            expr = new BinaryOpNode(expr, operator, right);
        }
        return expr;
    }

    private ExpressionNode multiplication() {
        ExpressionNode expr = primary();

        while (match(TokenType.MULTIPLY, TokenType.DIVIDE)) {
            Token operator = previous();
            ExpressionNode right = primary();
            expr = new BinaryOpNode(expr, operator, right);
        }
        return expr;
    }

    // Parses the most basic parts of an expression: literals, identifiers, or parenthesized expressions
    private ExpressionNode primary() {
        if (match(TokenType.INTEGER_LITERAL)) {
            return new LiteralNode(previous().literal);
        }
        if (match(TokenType.IDENTIFIER)) {
            return new IdentifierNode(previous());
        }
        if (match(TokenType.LPAREN)) {
            ExpressionNode expr = expression();
            consume(TokenType.RPAREN, "Expect ')' after expression.");
            return expr;
        }

        throw error(peek(), "Expect expression.");
    }

    // --- Helper methods for parser ---

    // Checks if the current token matches any of the given types. If so, consumes it.
    private boolean match(TokenType... types) {
        for (TokenType type : types) {
            if (check(type)) {
                advance();
                return true;
            }
        }
        return false;
    }

    // Consumes the current token if it's of the expected type, otherwise throws an error.
    private Token consume(TokenType type, String message) {
        if (check(type)) return advance();
        throw error(peek(), message);
    }

    // Checks if the current token is of the given type without consuming it.
    private boolean check(TokenType type) {
        if (isAtEnd()) return false;
        return peek().type == type;
    }

    // Advances to the next token and returns the previously current token.
    private Token advance() {
        if (!isAtEnd()) current++;
        return previous();
    }

    // Checks if the parser has reached the end of the token stream.
    private boolean isAtEnd() {
        return peek().type == TokenType.EOF;
    }

    // Returns the current token without consuming it.
    private Token peek() {
        return tokens.get(current);
    }

    // Returns the token that was just consumed.
    private Token previous() {
        return tokens.get(current - 1);
    }

    // Reports a parsing error.
    private RuntimeException error(Token token, String message) {
        System.err.println("Parser Error at " + token.line + ":" + token.column + ": " + message + " (Token: '" + token.lexeme + "')");
        // For simplicity, we just throw an exception. A real parser might attempt error recovery.
        return new RuntimeException("Syntax Error: " + message);
    }
}

// --- 5. ASTVisitor (Interpreter) ---

/**
 * Interface for the AST Visitor pattern.
 * Each visit method corresponds to an ASTNode type.
 * T is the return type of visiting a node (e.g., Integer for expressions, null for statements).
 */
interface ASTVisitor<T> {
    T visitProgramNode(ProgramNode node);
    T visitVarDeclNode(VarDeclNode node);
    T visitAssignmentNode(AssignmentNode node);
    T visitIfNode(IfNode node);
    T visitWhileNode(WhileNode node);
    T visitPrintNode(PrintNode node);
    T visitBinaryOpNode(BinaryOpNode node);
    T visitLiteralNode(LiteralNode node);
    T visitIdentifierNode(IdentifierNode node);
}

// --- 6. SymbolTable (Interpreter) ---

/**
 * Manages variables and their integer values during program execution.
 */
class SymbolTable {
    private final Map<String, Integer> variables; // Maps variable names to their integer values

    public SymbolTable() {
        this.variables = new HashMap<>();
    }

    /**
     * Declares a new variable and initializes it to 0.
     * Throws an error if the variable is already defined.
     */
    public void define(String name) {
        if (variables.containsKey(name)) {
            throw new RuntimeException("Semantic Error: Variable '" + name + "' already defined.");
        }
        variables.put(name, 0); // SLang variables are integers, initialized to 0
    }

    /**
     * Checks if a variable is defined.
     */
    public boolean exists(String name) {
        return variables.containsKey(name);
    }

    /**
     * Retrieves the value of a variable.
     * Throws an error if the variable is undefined.
     */
    public Integer get(String name) {
        if (!variables.containsKey(name)) {
            throw new RuntimeException("Semantic Error: Undefined variable '" + name + "'.");
        }
        return variables.get(name);
    }

    /**
     * Sets the value of an existing variable.
     * Throws an error if the variable is undefined.
     */
    public void set(String name, Integer value) {
        if (!variables.containsKey(name)) {
            throw new RuntimeException("Semantic Error: Undefined variable '" + name + "'.");
        }
        variables.put(name, value);
    }
}

// --- 7. Interpreter (Code Generation / Execution) ---

/**
 * Interprets the Abstract Syntax Tree (AST) to execute the SLang program.
 * Performs semantic checks during execution.
 */
class Interpreter implements ASTVisitor<Object> {
    private final SymbolTable symbolTable; // Manages variable state

    public Interpreter() {
        this.symbolTable = new SymbolTable();
    }

    /**
     * Starts the interpretation process from the root of the AST.
     * @param program The ProgramNode representing the entire SLang program.
     */
    public void interpret(ProgramNode program) {
        program.accept(this);
    }

    @Override
    public Object visitProgramNode(ProgramNode node) {
        for (StatementNode statement : node.statements) {
            statement.accept(this); // Execute each statement sequentially
        }
        return null; // A program itself doesn't return a value
    }

    @Override
    public Object visitVarDeclNode(VarDeclNode node) {
        symbolTable.define(node.identifier.lexeme);
        System.out.println("Interpreter: Declared variable '" + node.identifier.lexeme + "'.");
        return null;
    }

    @Override
    public Object visitAssignmentNode(AssignmentNode node) {
        String varName = node.identifier.lexeme;
        // Semantic check: variable must be declared before assignment
        if (!symbolTable.exists(varName)) {
            throw new RuntimeException("Semantic Error: Variable '" + varName + "' not declared before assignment at " + node.identifier.line + ":" + node.identifier.column);
        }
        Object value = node.value.accept(this); // Evaluate the expression on the right-hand side
        // Semantic check: ensure value is an Integer
        if (!(value instanceof Integer)) {
            throw new RuntimeException("Semantic Error: Type mismatch. Expected Integer for assignment to '" + varName + "' at " + node.identifier.line + ":" + node.identifier.column);
        }
        symbolTable.set(varName, (Integer) value);
        System.out.println("Interpreter: Assigned " + varName + " = " + value);
        return null;
    }

    @Override
    public Object visitIfNode(IfNode node) {
        Object conditionResult = node.condition.accept(this); // Evaluate the condition
        // Semantic check: IF condition must evaluate to an integer
        if (!(conditionResult instanceof Integer)) {
            throw new RuntimeException("Semantic Error: IF condition must evaluate to an integer (non-zero is true).");
        }
        // SLang condition logic: non-zero is true, zero is false
        if ((Integer) conditionResult != 0) {
            node.thenBranch.accept(this); // Execute the 'then' branch
        } else if (node.elseBranch != null) {
            node.elseBranch.accept(this); // Execute the 'else' branch if it exists
        }
        return null;
    }

    @Override
    public Object visitWhileNode(WhileNode node) {
        Object conditionResult = node.condition.accept(this);
        if (!(conditionResult instanceof Integer)) {
            throw new RuntimeException("Semantic Error: WHILE condition must evaluate to an integer (non-zero is true).");
        }

        // Loop as long as the condition is true (non-zero)
        while ((Integer) conditionResult != 0) {
            node.body.accept(this); // Execute the loop body
            conditionResult = node.condition.accept(this); // Re-evaluate condition for the next iteration
            if (!(conditionResult instanceof Integer)) {
                throw new RuntimeException("Semantic Error: WHILE condition must evaluate to an integer (non-zero is true).");
            }
        }
        return null;
    }

    @Override
    public Object visitPrintNode(PrintNode node) {
        Object value = node.expression.accept(this); // Evaluate the expression to be printed
        System.out.println("PRINT: " + value); // Output the result
        return null;
    }

    @Override
    public Object visitBinaryOpNode(BinaryOpNode node) {
        Object left = node.left.accept(this);
        Object right = node.right.accept(this);

        // Semantic check: binary operations only supported for integers
        if (!(left instanceof Integer) || !(right instanceof Integer)) {
            throw new RuntimeException("Semantic Error: Binary operations only supported for integers at " + node.operator.line + ":" + node.operator.column);
        }

        int lVal = (Integer) left;
        int rVal = (Integer) right;

        // Perform the arithmetic operation based on the operator type
        switch (node.operator.type) {
            case PLUS: return lVal + rVal;
            case MINUS: return lVal - rVal;
            case MULTIPLY: return lVal * rVal;
            case DIVIDE:
                if (rVal == 0) {
                    throw new RuntimeException("Runtime Error: Division by zero at " + node.operator.line + ":" + node.operator.column);
                }
                return lVal / rVal;
            default:
                throw new RuntimeException("Semantic Error: Unknown operator " + node.operator.lexeme + " at " + node.operator.line + ":" + node.operator.column);
        }
    }

    @Override
    public Object visitLiteralNode(LiteralNode node) {
        return node.value; // Return the literal value directly
    }

    @Override
    public Object visitIdentifierNode(IdentifierNode node) {
        String varName = node.identifier.lexeme;
        // Semantic check: variable must be defined to be read
        if (!symbolTable.exists(varName)) {
            throw new RuntimeException("Semantic Error: Undefined variable '" + varName + "' at " + node.identifier.line + ":" + node.identifier.column);
        }
        return symbolTable.get(varName); // Return the current value of the variable
    }
}

// --- 8. Compiler (Orchestration) ---

/**
 * Orchestrates the compilation and execution phases for SLang code.
 */
class Compiler {
    public void compileAndRun(String sourceCode) {
        System.out.println("\n--- Starting Compilation Process ---");

        // Phase 1: Lexical Analysis
        System.out.println("--- Lexical Analysis ---");
        Lexer lexer = new Lexer(sourceCode);
        List<Token> tokens = lexer.scanTokens();
        tokens.forEach(System.out::println); // Print all tokens for debugging/demonstration
        System.out.println("Lexical Analysis Complete. Found " + tokens.size() + " tokens.\n");

        // Phase 2: Parsing & AST Generation
        System.out.println("--- Parsing & AST Generation ---");
        Parser parser = new Parser(tokens);
        ProgramNode ast = parser.parse();
        System.out.println("AST Generation Complete. (AST structure not printed for brevity).\n");

        // Phase 3 & 4: Semantic Analysis & Interpretation
        System.out.println("--- Semantic Analysis & Interpretation ---");
        Interpreter interpreter = new Interpreter();
        interpreter.interpret(ast); // This step directly executes the code
        System.out.println("Interpretation Complete.\n");

        System.out.println("--- Compilation Process Finished ---");
    }
}

// --- 9. SLangCompilerApp (Main Application) ---

/**
 * Main application for the SLang Compiler Simulator.
 * Provides a command-line interface for users to enter and run SLang code.
 */
public class SLangCompilerApp {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        Compiler compiler = new Compiler();

        System.out.println("Welcome to the Siemens SLang Compiler Simulator!");
        System.out.println("Enter SLang code (type 'run' on a new line to compile and execute, 'exit' to quit):");
        System.out.println("--------------------------------------------------------------------------------------");
        System.out.println("Supported syntax:");
        System.out.println("  - Variable declaration: VAR <identifier>");
        System.out.println("  - Assignment: <identifier> = <expression>");
        System.out.println("  - Arithmetic: +, -, *, /");
        System.out.println("  - Control flow: IF (<condition>) <statement> [ELSE <statement>]");
        System.out.println("                  WHILE (<condition>) <statement>");
        System.out.println("  - Output: PRINT <expression>");
        System.out.println("  - Conditions: Integer expressions (0 is false, non-zero is true)");
        System.out.println("  - Note: IF/WHILE bodies are single statements. No block syntax like {}");
        System.out.println("--------------------------------------------------------------------------------------");
        System.out.println("Example Code:");
        System.out.println("VAR x");
        System.out.println("x = 10");
        System.out.println("VAR y");
        System.out.println("y = 1");
        System.out.println("WHILE (x) ");
        System.out.println("  PRINT x");
        System.out.println("  x = x - y");
        System.out.println("IF (x) PRINT 1 ELSE PRINT 0"); // Example of IF
        System.out.println("--------------------------------------------------------------------------------------");

        StringBuilder sourceCodeBuilder = new StringBuilder();
        while (true) {
            System.out.print("SLang> ");
            String line = scanner.nextLine();

            if (line.trim().equalsIgnoreCase("run")) {
                String sourceCode = sourceCodeBuilder.toString();
                try {
                    compiler.compileAndRun(sourceCode);
                } catch (Exception e) {
                    System.err.println("Compilation/Runtime Error: " + e.getMessage());
                }
                sourceCodeBuilder = new StringBuilder(); // Clear the buffer for the next program
                System.out.println("--------------------------------------------------------------------------------------");
            } else if (line.trim().equalsIgnoreCase("exit")) {
                System.out.println("Exiting SLang Compiler. Goodbye!");
                break;
            } else {
                sourceCodeBuilder.append(line).append("\n");
            }
        }
        scanner.close();
    }
}