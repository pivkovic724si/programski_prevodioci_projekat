package org;

import java.util.*;

import static org.TokenType.*;

class Scanner {
    private final String source;
    private final List<Token> tokens = new ArrayList<>();
    private int start =0 ;
    private int current= 0;
    private int line = 1;

    private static final int tab_space = 4;
    private final Deque<Integer> indentStack = new ArrayDeque<>();
    private boolean atLineStart = true;
    private int parenDepth;

    private static final Map<String, TokenType> keywords;

    static{
        keywords = new HashMap<>();
        keywords.put("true", TRUE);
        keywords.put("false", FALSE);
        keywords.put("string", STRING);
        keywords.put("number", NUMBER);
        keywords.put("and", AND);
        keywords.put("or", OR);
        keywords.put("if", IF);
        keywords.put("else", ELSE);
        keywords.put("text", TEXT);
        keywords.put("choice", CHOICE);
        keywords.put("inventory", INVENTORY);
        keywords.put("stats", STATS);
        keywords.put("hp", HP);
        keywords.put("add", ADD);
        keywords.put("remove", REMOVE);
        keywords.put("go", GO);
        keywords.put("has", HAS);
        keywords.put("start", START);
        keywords.put("nil", NIL);
        keywords.put("scene", SCENE);
        keywords.put("location", LOCATION);
        keywords.put("scenario", SCENARIO);
        keywords.put("end",END);
        keywords.put("states",STATES);
        keywords.put("next",NEXT);
        keywords.put("prev",PREV);
        keywords.put("var", VAR);
        keywords.put("fun", FUN);

    }

    Scanner(String source) {
        this.source = source;
        indentStack.push(0);
    }

    List<Token> scanTokens(){
        while(!isAtEnd()){

            if(atLineStart){
                atLineStart = false;
                indendation();
                if(isAtEnd())break;
            }

            start = current;
            scanToken();
        }

        addNewLine();

        while(indentStack.peek()>0){
            indentStack.pop();
            tokens.add(new Token (DEDENT,"",null,line));
        }

        tokens.add(new Token(EOF,"",null,line));
        return tokens;
    }

    private void indendation(){
        int width = 0;
        while(true){
            char c = peek();
            if(c == ' ') width++;
            else if(c == '\t') width+= tab_space;
            else break;
            advance();
        }

        if(isAtEnd() || peek() == '\n' || peek() == '\r' || (peek()=='/' && peekNext()=='/')) return;
        if(parenDepth>0)return;

        if(width > indentStack.peek()){
            indentStack.push(width);
            tokens.add(new Token(INDENT,"",null,line));
            return;
        }

        while(width <indentStack.peek()){
            indentStack.pop();
            tokens.add(new Token(DEDENT,"",null,line));
        }

        if(width != indentStack.peek()){
            OUAT.error(line, "Indentation doesnt match any oter block.");
        }
    }

    private void scanToken(){
        char c = advance();
        switch(c){
            case '(': addToken(LEFT_PAREN); break;
            case ')': addToken(RIGHT_PAREN); break;
            case '}': addToken(RIGHT_BRACE); break;
            case '{': addToken(LEFT_BRACE); break;
            case ',': addToken(COMMA); break;
            case '.': addToken(DOT); break;
            case '-': addToken(MINUS); break;
            case ':': addToken(COLON); break;
            case '+': addToken(PLUS); break;
            case '*': addToken(STAR); break;
            case '!': addToken(match('=') ? BANG_EQUAL : BANG); break;
            case '=': addToken(match('=') ? EQUAL_EQUAL : EQUAL); break;
            case '<': addToken(match('=') ? LESS_EQUAL : LESS); break;
            case '>': addToken(match('=') ? GREATER_EQUAL : GREATER); break;
            case '/':
                if(match('/')){
                    while(peek() != '\n' && !isAtEnd()) advance();
                }
                else{
                    addToken(SLASH);
                }
                break;
            case ' ':
            case '\r':
            case '\t':
                break;
            case '\n':
                if(parenDepth==0) addNewLine();
                line++;
                atLineStart = true;
                break;

            case '"': string(); break;

            default:
                if(isDigit(c)){
                    number();
                }
                else if(isAlpha(c)){
                    identifier();
                }
                else{
                    if(c == ';')
                        OUAT.error(line, "Unexpected character '" + c + "' (Use indentations instead)");
                    else
                        OUAT.error(line, "Unexpected character '" + c + "'");
                }

                break;
        }
    }

    private void identifier(){
        while(isAlphaNumeric(peek())) advance();;

        String text = source.substring(start,current);
        TokenType type = keywords.get(text);
        if(type == null) type =IDENTIFIER;

        addToken(type);
    }

    private void number(){
        while(isDigit(peek())) advance();

        if(peek()=='.' && isDigit(peekNext())){
            advance();

            while(isDigit(peek())) advance();
        }

        addToken(NUMBER, Double.parseDouble(source.substring(start,current)));
    }

    private void string(){
        while (peek() != '"' && !isAtEnd()){
            if(peek() == '\n') line++;
            advance();
        }

        if(isAtEnd()){
            OUAT.error(line, "Unexpected end of string");
            return;
        }

        advance();

        String value = source.substring(start+1,current-1);
        addToken(STRING,value);
    }

    private boolean match(char expected){
        if (isAtEnd()) return false;
        if (source.charAt(current) != expected) return false;
        current++;
        return true;
    }

    private char peek(){
        if(isAtEnd()) return '\0';
        return source.charAt(current);
    }

    private char peekNext(){
        if(current + 1 >= source.length()) return '\0';
        return source.charAt(current + 1);
    }

    private boolean isAlpha(char c){
        return (c >= 'a' && c <= 'z')||(c >= 'A' && c <= 'Z') || c == '_';
    }

    private boolean isAlphaNumeric(char c){
        return isAlpha(c) || isDigit(c);
    }

    private boolean isDigit(char c){
        return c >= '0' && c <= '9';
    }

    private boolean isAtEnd(){
        return current >= source.length();
    }

    private char advance(){
        return source.charAt(current++);
    }

    private void addNewLine(){
        if(tokens.isEmpty()) return;
        TokenType last = tokens.get(tokens.size() -1).type;
        if(last == NEWLINE || last == INDENT || last == DEDENT) return;
        tokens.add(new Token(NEWLINE,"",null,line));
    }

    private void addToken(TokenType type){
        addToken(type,null);
    }

    private void addToken(TokenType type, Object literal){
        String text = source.substring(start,current);
        tokens.add(new Token(type,text,literal,line));
    }
}
