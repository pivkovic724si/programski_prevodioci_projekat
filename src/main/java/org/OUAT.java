package org;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

public class OUAT {
    private static final Interpreter interpreter = new Interpreter();
    static boolean hadError = false;
    static boolean hadRuntimeError = false;

    public static void main(String[] args) throws IOException {
        if(args.length>1){
            System.out.println("Usage: jlox [script]");
            System.exit(64);
        }
        else if(args.length==1){
            runFile(args[0]);
        }
        else{
            runPrompt();
        }
    }

    private static void runFile(String path) throws IOException {
        byte[] bytes = Files.readAllBytes(Paths.get(path));
        run(new String(bytes, Charset.defaultCharset()));

        //Pokayuje error u exit kodu
        if(hadError) System.exit(65);
        if(hadRuntimeError) System.exit(70);
    }

    private static void runPrompt() throws IOException {
        InputStreamReader input = new InputStreamReader(System.in);
        BufferedReader reader = new BufferedReader(input);

        for(;;){
            System.out.print("> ");
            String line = reader.readLine();
            if (line == null) break;
            run(line);
            hadError = false;
        }
    }

    private static void run(String source){
        Scanner scanner = new Scanner(source);
        List<Token> tokens = scanner.scanTokens();
        System.out.println("==== TOKENS ====");
        for(Token token : tokens){
            printToken(token);
        }
        if(hadError) return;
        Parser parser = new Parser(tokens);
        List<Stmt> statements = parser.parse();
        if(hadError) return;

        System.out.println("==== AST ====");
        System.out.println(new AstPrinter().print(statements));

        System.out.println("==== SEMANTICS ====");
        new Resolver().resolve(statements);
        if(hadError) return;

        interpreter.interpret(statements);
    }

    static void error(int line, String message){
        report(line,"",message);
    }

    private static void report(int line, String where, String message){
        System.err.println(
                "[line "+line+"] Error"+ where+": "+message
        );
        hadError = true;
    }

    static void error (Token token, String message){
        if (token.type == TokenType.EOF){
            report(token.line," at end", message);
        }
        else if(token.type ==TokenType.INDENT){
            report(token.line," at indentation", message);
        }
        else if(token.type ==TokenType.DEDENT){
            report(token.line," at end of block",message);
        }
        else if(token.type ==TokenType.NEWLINE){
            report(token.line," at end of line",message);
        }
        else{
            report(token.line, " at '" + token.lexeme + "'", message);
        }

    }

    static void runtimeError(RuntimeError error){
        System.err.println(error.getMessage()+ "\n[line " + error.token.line +"]");
        hadRuntimeError = true;
    }

    private static void printToken(Token token){
        System.out.println("%-4d %-12s %s".formatted(token.line,token.type,token.lexeme));
    }
}