package org;

import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.*;

import static org.TokenType.*;

class Parser {
    private static class ParseError extends RuntimeException {}

    private final List<Token> tokens;
    private int current = 0;

    private enum Context {TOP,SCENE,LOCATION,SCENARIO,CHOICE}
    private Context context = Context.TOP;

    Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    List<Stmt> parse() {
        List<Stmt> statements = new ArrayList<>();
        while(!isAtEnd()) {
            if(check(DEDENT)) {
                error(peek(),"Unexpected end of block");
                advance();
                continue;
            }
            statements.add(declaration());
        }

        return statements;
    }

    private Expr expression(){
        return assignment();
    }

    private Stmt declaration(){
        try{
            if (match(FUN)) return function("function");
            if(match(STATES)) return statesDeclaration();
            if(match(INVENTORY)) return inventoryDeclaration();
            if (match(SCENE)) return sceneDeclaration();
            if (match(VAR)) return varDeclaration();


            //if (match(LOCATION)) return locationDeclaration();

            return statement();
        } catch(ParseError error){
            synchronize();
            return null;
        }
    }

    private Stmt.Function function(String kind){
        Token name = consume(IDENTIFIER,  "Expect " +" name.");
        consume(LEFT_PAREN, "Expect '(' after "+kind+" name.");
        List<Token> parameters = new ArrayList<>();
        if(!check(RIGHT_PAREN)){
            do {
                if (parameters.size() >= 255){
                    error(peek(),"Cant have more than 255 parameters.");
                }
                parameters.add(consume(IDENTIFIER, "Expect parameter name."));
            }while(match(COMMA));
        }
        consume(RIGHT_PAREN, "Expect ')' after parameters.");

        consume(COLON,"Expect ':' before "+kind+" body");
        consume(NEWLINE,"Expect new line before body.");
        consume(INDENT, "Expect indentation before body.");
        List<Stmt> body = block();
        return new Stmt.Function(name,parameters,body);
    }

    private Stmt statesDeclaration(){
        consume(COLON,  "Expect ':' after states declaration.");
        List<Token> names = new ArrayList<>();
        List <Expr> initializers = new ArrayList<>();

        do{
            Token name = consume(IDENTIFIER,  "Expect variable name.");
            consume(EQUAL,"Expect '=' after identifier");
            Expr initializer = expression();
            names.add(name);
            initializers.add(initializer);
        }while(match(COMMA));
        consume(NEWLINE, "Expect new line after states declaration.");
        return new Stmt.States(names,initializers);
    }

    private Stmt inventoryDeclaration(){
        consume(COLON, "Expect ':' after inventory declaration.");
        Map<String,Integer> items = inventoryChange();
        consume(NEWLINE, "Expect new line after inventory declaration.");
        return new Stmt.Inventory(items);
    }

    private Stmt sceneDeclaration(){
        Context previous = context;
        context = Context.SCENE;
        Token name;
        List<Stmt> statements = new ArrayList<>();
        List<Stmt.Location> locations = new ArrayList<>();
        try {
            name = placeIndentCheck("scene");
            while (!check(DEDENT) && !isAtEnd()) {
                try {
                    if (match(LOCATION)) locations.add(locationDeclaration());

                    else statements.add(statement());
                } catch (ParseError error) {

                    synchronize();
                }
            }
        }
          finally{
            context = previous;
        }
        consume(DEDENT, "Expect end of indented block.");
       return new Stmt.Scene(name,statements,locations);
    }

    private Stmt.Location locationDeclaration(){
        Context previous = context;
        context = Context.LOCATION;
        List<Stmt> statements = new ArrayList<>();
        List<Stmt.Scenario> scenarios = new ArrayList<>();
        Token name;
        try {
            name =  placeIndentCheck("location");
            while (!check(DEDENT) && !isAtEnd()) {
                try {
                    if (match(SCENARIO)) scenarios.add(scenarioDeclaration());
                    else statements.add(statement());
                } catch (ParseError error) {
                    synchronize();
                }
            }
        }
         finally{
            context = previous;
        }
        consume(DEDENT, "Expect end of indented block.");
        return new Stmt.Location(name,statements,scenarios);
    }

    private Stmt.Scenario scenarioDeclaration(){
        Context previous = context;
        context = Context.SCENARIO;
        List<Stmt> statements = new ArrayList<>();
        Token name;
        try {
            name = placeIndentCheck("scenario");
            while (!check(DEDENT) && !isAtEnd()) {
                try {
                    if (match(CHOICE)) statements.add(choiceDeclaration());
                    else statements.add(statement());
                } catch (ParseError error) {
                    synchronize();
                }

            }
        }
        finally{
            context = previous;
        }
        consume(DEDENT, "Expect end of indented block.");
        return new Stmt.Scenario(name,statements);
    }

    private Stmt.Choice choiceDeclaration(){
        Context previous = context;
        context = Context.CHOICE;
        Token name;
        Expr condition =null;
        Stmt statements;
        try {
            name = consume(STRING, "Expect string name.");
            if (match(IF)) condition = expression();
            consume(COLON, "Expect ':' after choice name");
            statements = body();
        }
        finally {
            context = previous;
        }
        return new Stmt.Choice(name,statements,condition);
    }

    private Stmt varDeclaration(){
        Token name = consume(IDENTIFIER,  "Expect variable name.");

        Expr initializer = null;
        if (match(EQUAL)){
            initializer = expression();
        }

        consume(NEWLINE, "Expect new line after variable declaration.");
        return new Stmt.Var(name,initializer);
    }

    private Stmt statement(){
        if (match(IF)) return ifStatements();
        return simpleStatement();
    }

    private Stmt simpleStatement(){
        if (match(TEXT)) return printStatement();
        if(match(START)) return startStatement();
        if (match(GO)) return goStatement();
        if(match(ADD)) return addStatement();
        if(match(REMOVE)) return removeStatement();
        if (check(INDENT)) {
            error(peek(),"Unexpected indentation");
            advance();
            return new Stmt.Block(block());
        }
        return expressionStatement();
    }

    private Stmt ifStatements(){
        Expr condition = expression();
        consume(COLON, "Expect ':' after if condition");

        Stmt thenBranch = body();
        Stmt elseBranch = null;
        if(match(ELSE)){
            if(match(IF)){
                elseBranch = ifStatements();
            }
            else{
                consume(COLON, "Expect ':' after else");
                elseBranch = body();
            }
        }

        return new Stmt.If(condition, thenBranch, elseBranch);
    }

    private Stmt startStatement(){
        Token name = null;
        Token place;
        switch(peek().type){
            case SCENE:
                if(context != Context.TOP ) throw error(previous(),"Unexpected scope for start scene");
                name = consume(SCENE,"Expect scene,location or scenario after start declaration");
                break;
            case LOCATION:
                if(context != Context.SCENE ) throw error(previous(),"Unexpected scope for start location");
                name = consume(LOCATION,"Expect scene,location or scenario after start declaration");
                break;
            case SCENARIO:
                if(context != Context.LOCATION ) throw error(previous(),"Unexpected scope for start scenario");
                name = consume(SCENARIO,"Expect scene,location or scenario after start declaration");
                break;
            default:
                throw error(peek(),"Unexpected token after start declaration");
        }
        consume(EQUAL,"Expect equal after start declaration");
        place = (consume(IDENTIFIER,"Expect identifier after start declaration"));

        consume(NEWLINE,"Expect new line after start declaration");

        return new Stmt.Start(name, place);
    }

    private Stmt goStatement(){   // trenutno rusi program vas choicea
        if(context != Context.CHOICE ) throw error(previous(),"Unexpected scope for go statement");

        Token keyword = previous();
        List<Token> arguments = new ArrayList<>();

        if(match(END)) arguments.add(previous());
        else if(match(PREV)) arguments.add(previous());
        else if(match(IDENTIFIER)){
            arguments.add(previous());
            while(match(DOT)){
                arguments.add(consume(IDENTIFIER, "Expect identifier after path."));
            }
        }
        if(arguments.isEmpty()) throw error(peek(), "Expect 'end', 'prev' or path.");
        consume(NEWLINE, "Expect new line after go statement.");
        return new Stmt.Go(keyword,arguments);
    }

    private Stmt addStatement(){
        if(context != Context.CHOICE ) throw error(previous(),"Unexpected scope for go statement");

        Map<String,Integer> items = inventoryChange();
        consume(NEWLINE, "Expect new line after add statement.");
        return new  Stmt.Add(items);
    }

    private Stmt removeStatement(){
        if(context != Context.CHOICE ) throw error(previous(),"Unexpected scope for go statement");

        Map<String,Integer> items = inventoryChange();
        consume(NEWLINE, "Expect new line after remove statement.");
        return new Stmt.Remove(items);
    }

    private Stmt printStatement(){
        Expr value = expression();
        consume(NEWLINE, "Expect new line after value.");
        return new Stmt.Print(value);
    }


    private Stmt expressionStatement(){
        Expr expr = expression();
        consume(NEWLINE, "Expect new line after expression.");
        return new Stmt.Expression(expr);
    }



    private List<Stmt> block(){
        List<Stmt> statements = new ArrayList<>();

        while(!check(DEDENT) && !isAtEnd()) {
            try{
                statements.add(statement());
            }
            catch(ParseError error){
                synchronize();
            }

        }
        consume(DEDENT, "Expect end of indented block.");
        return statements;
    }
    private Stmt body(){
        if(match(NEWLINE)){
            consume(INDENT,"Expect an indented block after ':'.");
            return new Stmt.Block(block());
        }

        return statement();
    }

    private Token placeIndentCheck(String type){
        Token name = consume(IDENTIFIER, "Expect "+type+" name.");
        consume(COLON, "Expect ':' after "+type+" name.");
        consume(NEWLINE,"Expect new line after "+ type+" declaration.");
        consume(INDENT, "Expect indentation after "+type+" declaration.");

        return name;
    }

    private Map<String,Integer> inventoryChange(){
        Map<String,Integer>items= new HashMap<>();
        do{
            Token name = consume(IDENTIFIER,"Expect item name after inventory change declaration.");
            Integer amount = checkItemNumber(name);
            items.put(name.lexeme,items.getOrDefault(name.lexeme,0) + amount);
        }while(match(COMMA));
        return items;
    }

    private Integer checkItemNumber(Token token){
        int amount = 1;
        if(match(LEFT_PAREN)){
            Double value = (Double) consume(NUMBER,"Expect amount after '(' .").literal;
            if(value %1 !=0 || value <=0) error(token,"Expect a positive whole number as amount, not '"+value+"'");
            amount = value.intValue();
            consume(RIGHT_PAREN, "Expect ')' after amount.");
        }
        return amount;
    }

    private Expr assignment(){
        Expr expr = or();

        if(match(EQUAL)){
            Token equals = previous();
            Expr value = assignment();
            if(expr instanceof Expr.Variable){
                Token name = ((Expr.Variable)expr).name;
                return new Expr.Assign(name, value);
            }

            error(equals, "Invalid assignment target.");
        }

        return expr;
    }

    private Expr or(){
        Expr expr = and();

        while(match(OR)){
            Token operator = previous();
            Expr right = and();
            expr = new Expr.Logical(expr, operator, right);
        }

        return expr;
    }

    private Expr and(){
        Expr expr = equality();

        while(match(AND)){
            Token operator = previous();
            Expr right = equality();
            expr = new Expr.Logical(expr, operator, right);
        }

        return expr;
    }

    private Expr equality(){
        Expr expr =  comparison();

        while(match(BANG_EQUAL, EQUAL_EQUAL)){
            Token operator = previous();
            Expr right = comparison();
            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

    private Expr comparison(){
        Expr expr = term();

        while(match(GREATER,GREATER_EQUAL, LESS, LESS_EQUAL)){
            Token operator = previous();
            Expr right = term();
            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

    private Expr term(){
        Expr expr = factor();

        while(match(MINUS,PLUS)){
            Token operator = previous();
            Expr right = factor();
            expr = new Expr.Binary(expr,operator, right);
        }

        return expr;
    }

    private Expr factor(){
        Expr expr = unary();

        while (match(SLASH,STAR)){
            Token operator = previous();
            Expr right = unary();
            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

    private Expr unary(){
        if (match(BANG,MINUS)){
            Token operator = previous();
            Expr right = unary();
            return new Expr.Unary(operator, right);
        }

        return call();
    }

    private Expr finishCall(Expr callee){
        List<Expr> arguments = new ArrayList<>();
        if(!check(RIGHT_PAREN)){
            do{
                if(arguments.size() >= 255){
                    error(peek(), "Cant have more than 255 arguments.");
                }
                arguments.add(expression());
            }
            while(match(COMMA));
        }

        Token paren = consume(RIGHT_PAREN, "Expect ')' after arguments.");

        return new Expr.Call(callee,paren,arguments);
    }

    private Expr call(){
        Expr expr = primary();

        while(true){
            if (match(LEFT_PAREN)) {
                expr = finishCall(expr);
            }
            else{
                break;
            }
        }
        return expr;
    }


    private Expr primary(){
        if (match(FALSE)) return new Expr.Literal(false);
        if (match(TRUE)) return new Expr.Literal(true);
        if (match(NIL)) return new Expr.Literal(null);
        if(match(HAS)) {
            Token item = consume(IDENTIFIER, "Expect item name after 'has'.");
            int amount = checkItemNumber(item);
            return new Expr.Has(item,amount);
        }
        if (match(NUMBER,STRING)){
            return new Expr.Literal(previous().literal);
        }

        if (match(IDENTIFIER)){
            return new Expr.Variable(previous());
        }

        if (match(LEFT_PAREN)){
            Expr expr = expression();
            consume(RIGHT_PAREN, "Expect ')' after expression.");
            return new Expr.Grouping(expr);
        }

        throw error(peek(), "Expect exxpression.");
    }

    private boolean match(TokenType... types){
        for (TokenType type : types) {
            if (check(type)){
                advance();
                return true;
            }
        }
        return false;
    }

    private Token consume(TokenType type, String message){
        if (check(type)) return advance();

        throw error(peek(),message);
    }

    private boolean check(TokenType type){
        if (isAtEnd()) return false;
        return peek().type == type;
    }

    private Token advance(){
        if(!isAtEnd()) current++;
        return previous();
    }

    private boolean isAtEnd(){
        return peek().type == EOF;
    }

    private Token peek(){
        return tokens.get(current);
    }

    private Token previous(){
        return tokens.get(current-1);
    }

    private ParseError error(Token token, String message){
        OUAT.error(token, message);
        return new ParseError();
    }

    private void synchronize(){

        while (!isAtEnd()){

            if(check(DEDENT))return; //ako je kraj bloka neka ga samo block() zatvori
            if(check(INDENT)){
                skipBlock();
                return;
            }

            advance();
            if(previous().type ==  NEWLINE) {
                if(check(INDENT)) skipBlock();
                return;
            }

            switch(peek().type){
                case IF:
                case SCENE:
                case LOCATION:
                case SCENARIO:
                case CHOICE:
                case INVENTORY:
                case HP:
                case ADD:
                case GO:
                case STATES:
                case END:
                case TEXT:
                case VAR:
                    return;
            }
        }
    }

    private void skipBlock(){
        advance();
        int depth = 1;
        while(depth>0 && !isAtEnd()){
            if(check(INDENT)) depth++;
            else if(check(DEDENT)) depth--;
            advance();
        }
    }

}
