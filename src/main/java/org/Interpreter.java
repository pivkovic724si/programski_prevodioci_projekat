package org;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.*;

public class Interpreter implements Expr.Visitor<Object>, Stmt.Visitor<Void> {

    BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));

    final Environment globals = new Environment();
    private Environment environment = globals;

    final Map<String,Integer> inventory = new HashMap<>();
    final Map<String,OUATScene> scenes = new LinkedHashMap<>();
    private Object currentSpace = null;
    private Token startScenePath = null;
    private List<Stmt.Choice> currentChoices = new ArrayList<>();

    Interpreter() {
        globals.define("clock", new OUATCallable(){

            @Override
            public int arity() {return 0;}

            @Override
            public Object call(Interpreter interpreter, List<Object> arguments){
                return (double)System.currentTimeMillis()/1000.0;
            }

            @Override
            public String toString(){return "<native fn>";}
        });
    }

    void interpret(List<Stmt> statements){

        try{
            for (Stmt statement: statements){
                execute(statement);
            }
            startGame();
        }catch (RuntimeError error) {
            OUAT.runtimeError(error);
        }
    }

    void startGame(){
        OUATScene startScene = null;
        if(startScenePath != null){
            startScene = scenes.get(startScenePath.lexeme);
            if(startScene == null){
                throw new RuntimeError(startScenePath,
                        "Can't find scene '"+startScenePath.lexeme+"'");
            }

        }
        else{
            if(scenes.isEmpty())return;
            startScene=scenes.values().iterator().next();
        }
        OUATScenario scenario = enterTarget(startScene,null);
        ArrayDeque<OUATScenario> prevStack = new ArrayDeque<>();

        while(true){
            if(scenario == null) return;
            System.out.println("---------- "+scenario.getDeclaration().name.lexeme+" ----------");
            Go go = executeScenario(scenario);
            if(go == null) continue;
            if(go.arguments.get(0).type == TokenType.END ) return;
            if(go.arguments.get(0).type == TokenType.PREV ){
                if(prevStack.isEmpty()) return;
                scenario = enterTarget(prevStack.pop(),scenario);
                continue;
            }
            prevStack.push(scenario);
            scenario = enterTarget(findTarget(go,scenario),scenario);

        }
    }

    OUATScenario enterTarget(Object target, OUATScenario scenario){
        OUATLocation location = (scenario == null) ? null : scenario.getParent();
        OUATScene scene = (location ==null) ? null : location.getParent();

        if(target instanceof OUATScene sc){
            sc.runStatements(this);
            OUATLocation loc = sc.getStartLocation();
            if(loc == null) return null;
            loc.runStatements(this);
            return loc.getStartScenario();
        }
        if(target instanceof OUATLocation loc){
            if(loc.getParent() != scene) loc.getParent().runStatements(this);
            loc.runStatements(this);
            return loc.getStartScenario();
        }

        OUATScenario scen = (OUATScenario)target;
        OUATLocation loc = scen.getParent();
        if(loc.getParent()!=scene) loc.getParent().runStatements(this);
        if(loc != location) loc.runStatements(this);
        return scen;
    }

    Object findTarget(Go go, OUATScenario scenario){
        List<Token> path = go.arguments;
        Token next = path.get(0);
        OUATLocation location = scenario.getParent();
        OUATScene scene = location.getParent();

        if(location.getScenarios().containsKey(next.lexeme)){
            if(path.size() >1){
                throw new RuntimeError(path.get(1),"'"+next.lexeme+"' is a scenario, it has no children");
            }
            return location.getScenarios().get(next.lexeme);
        }
        if(scene.getLocations().containsKey(next.lexeme)){
            return descendFromLocation(scene.getLocations().get(next.lexeme),path,1);
        }
        if(scenes.containsKey(next.lexeme)){
            return descendFromScene(scenes.get(next.lexeme),path,1);
        }

        throw new RuntimeError(next,"Can't find '"+next.lexeme+"'.");
    }

    private Object descendFromScene(OUATScene scene, List<Token> path, int i){
        if( i ==path.size()) return scene;
        Token name = path.get(i);
        OUATLocation location = scene.getLocations().get(name.lexeme);
        if(location ==null){
            throw new RuntimeError(name,
                    "Scene '"+path.get(i-1).lexeme+ "' has no location '"+name.lexeme+"'.");
        }
        return descendFromLocation(location,path,i+1);
    }

    private Object descendFromLocation(OUATLocation location, List<Token> path, int i){
        if(i==path.size()) return location;
        Token name = path.get(i);
        OUATScenario scenario = location.getScenarios().get(name.lexeme);
        if(scenario==null){
            throw new RuntimeError(name,
                    "Location '"+path.get(i-1).lexeme+"' has no scenario '"+name.lexeme+"'.");
        }
        if(i+1 < path.size()){
            throw new RuntimeError(path.get(i+1),"'"+name.lexeme+"' is a scenario, it has no children");
        }
        return scenario;
    }

    @Override
    public Object visitLiteralExpr(Expr.Literal expr){
        return expr.value;
    }

    @Override
    public Object visitLogicalExpr(Expr.Logical expr){
        Object left = evaluate(expr.left);

        if(expr.operator.type == TokenType.OR){
            if(isTruthy(left)) return left;
        } else{
            if(!isTruthy(left)) return left;
        }

        return evaluate(expr.right);
    }

    @Override
    public Object visitGroupingExpr(Expr.Grouping expr){
        return evaluate(expr.expression);
    }

    private Object evaluate(Expr expr){
        return expr.accept(this);
    }

    private void execute(Stmt stmt){
        stmt.accept(this);
    }

    void executeBlock(List<Stmt> statements, Environment environment){
        Environment previous = this.environment;
        try{
            this.environment = environment;

            for(Stmt statement: statements){
                execute(statement);
            }
        } finally{
            this.environment = previous;
        }
    }

    Go executeScenario(OUATScenario scenario){
        Environment previous = this.environment;
        Map<Character,Stmt.Choice> choices = new HashMap<>();
        int count = 0;
        scenario.enter(this);
        try{
            this.environment = scenario.getEnvironment();

            for(Stmt.Choice choice: currentChoices){
                if(choice.condition==null || isTruthy(evaluate(choice.condition))){
                    choices.put((char)('a'+count), choice);
                    System.out.println((char)('a'+(count++)) +") "+choice.name.literal);
                }
            }
            if(choices.isEmpty()){
                System.out.println("a) Go back");
            }
            while(true){
                String choice = reader.readLine();
                if(choice==null) {
                    Token end = new Token(TokenType.END,"end",null,0);
                    return new Go(List.of(end));
                }
                if(choice.length()!= 1){
                    System.out.println("Invalid choice length:"+choice);
                    continue;
                }
                choice = choice.toLowerCase();
                if(choices.isEmpty() && choice.charAt(0)=='a'){
                    Token prev = new Token(TokenType.PREV, "prev",null,0);
                    return new Go(List.of(prev));
                }
                if(choices.containsKey(choice.charAt(0))){
                    execute(choices.get(choice.charAt(0)).body);
                    break;
                }
                else{
                    System.out.println("Invalid choice: "+choice);
                }
            }

        }catch(IOException e){
            throw new RuntimeException("Unexpected input-reading error.");
        }
        catch(Go goArguments){
            return goArguments;
        }
        finally{
            this.environment = previous;
        }
        return null;
    }

    void emptyChoices(){
        currentChoices.clear();
    }

    @Override
    public Void visitBlockStmt(Stmt.Block stmt){
        executeBlock(stmt.statements, new Environment(environment));
        return null;
    }

    @Override
    public Void visitExpressionStmt(Stmt.Expression stmt){
        evaluate(stmt.expression);
        return null;
    }

    @Override
    public Void visitFunctionStmt(Stmt.Function stmt){
        OUATFunction function = new OUATFunction(stmt);
        environment.define(stmt.name.lexeme, function);
        return null;
    }

    @Override
    public Void visitStatesStmt(Stmt.States stmt){

        for(int i= 0;i<stmt.names.size();i++){
            Object value = evaluate(stmt.initializers.get(i));
            if(environment.exists(stmt.names.get(i))){
                throw new RuntimeError(stmt.names.get(i),"State '"+stmt.names.get(i).lexeme+"' already defined");
            }
            environment.define(stmt.names.get(i).lexeme, value);
        }

        return null;
    }

    @Override
    public Void visitInventoryStmt(Stmt.Inventory stmt){
        for(Map.Entry<String,Integer> entry : stmt.items.entrySet()){
            String name =entry.getKey();
            int amount = entry.getValue();
            inventory.put(name,inventory.getOrDefault(name,0) + amount);
        }
        return null;
    }

    @Override
    public Void visitSceneStmt(Stmt.Scene stmt){
        if(scenes.containsKey(stmt.name.lexeme)){
            throw new RuntimeError(stmt.name,"Scene '"+stmt.name.lexeme+"' already exists.");
        }
        OUATScene scene = new OUATScene(stmt,new Environment(globals));
        scenes.put(stmt.name.lexeme, scene);
        return null;
    }

    @Override
    public Void visitLocationStmt(Stmt.Location stmt){
        throw new RuntimeError(stmt.name, "Location '"+stmt.name.lexeme+"' cant be accessed directly.");
    }

    @Override
    public Void visitScenarioStmt(Stmt.Scenario stmt){
        throw new RuntimeError(stmt.name, "Scenario '"+stmt.name.lexeme+"' cant be accessed directly.");
    }

    @Override
    public Void visitChoiceStmt(Stmt.Choice stmt) {
        currentChoices.add(stmt);
        return null;
    }

    @Override
    public Void visitIfStmt(Stmt.If stmt){
        if(isTruthy(evaluate(stmt.condition))){
            execute(stmt.thenBranch);
        }
        else if(stmt.elseBranch != null){
            execute(stmt.elseBranch);
        }
        return null;
    }

    @Override
    public Void visitStartStmt(Stmt.Start stmt){
        switch(stmt.name.type){

            case TokenType.SCENE:
                if(currentSpace==null){
                    startScenePath = stmt.place;
                }
                break;
            case TokenType.LOCATION:
                if(currentSpace instanceof OUATScene){
                    OUATLocation location =(((OUATScene) currentSpace).getLocations().get(stmt.place.lexeme));
                    if(location!=null) ((OUATScene) currentSpace).setStartLocation(location);
                    else {
                        throw new RuntimeError(stmt.place,
                                "Scene '"+((OUATScene) currentSpace).getDeclaration().name.lexeme+"' has no location '" + stmt.place.lexeme + "'.");
                    }
                }
                break;
            case TokenType.SCENARIO:
                if(currentSpace instanceof OUATLocation){
                    OUATScenario scenario = ((OUATLocation) currentSpace).getScenarios().get(stmt.place.lexeme);
                    if(scenario !=null) ((OUATLocation) currentSpace).setStartScenario(scenario);
                    else{
                        throw new RuntimeError(stmt.place,
                                "Location '"+((OUATLocation) currentSpace).getDeclaration().name.lexeme+"' has no scenario '" + stmt.place.lexeme + "'.");
                    }
                }
                break;
            default:
                throw new RuntimeError(stmt.name,"Unexpected start statement scope declaration");

        }
        return null;
    }

    @Override
    public Void visitGoStmt(Stmt.Go stmt){
        List<Token> arguments = new ArrayList<>();
        if(stmt.arguments.size()>0){
            arguments  = stmt.arguments;
        }

        throw new Go(arguments);
    }

    @Override
    public Void visitAddStmt(Stmt.Add stmt){
        for(Map.Entry<String,Integer> entry : stmt.items.entrySet()){
            String name =entry.getKey();
            int amount = entry.getValue();
            inventory.put(name,inventory.getOrDefault(name,0) + amount);
        }
        return null;
    }

    @Override
    public Void visitRemoveStmt(Stmt.Remove stmt){
        for(Map.Entry<String,Integer> entry : stmt.items.entrySet()){
            String name =entry.getKey();
            int amount = entry.getValue();
            if(inventory.containsKey(name)){
                if(inventory.get(name)-amount<=0){
                    inventory.remove(name);
                }
                else{
                    inventory.replace(name,inventory.get(name)-amount);
                }
            }
        }
        return null;
    }

    @Override
    public Void visitPrintStmt(Stmt.Print stmt){
        Object value = evaluate(stmt.expression);
        System.out.println(stringify(value));
        return null;
    }

    @Override
    public Void visitVarStmt(Stmt.Var stmt){
        Object value =null;
        if (stmt.initializer != null){
            value = evaluate(stmt.initializer);
        }

        environment.define(stmt.name.lexeme, value);
        return null;
    }

    @Override
    public Object visitAssignExpr(Expr.Assign expr){
        Object value = evaluate(expr.value);
        environment.assign(expr.name, value);
        return value;
    }

    @Override
    public Object visitUnaryExpr(Expr.Unary expr){
        Object right = evaluate(expr.right);

        switch(expr.operator.type){
            case BANG:
                return !isTruthy(right);
            case MINUS:
                checkNumberOperand(expr.operator,right);
                return -(double)right;
        }

        return null;
    }

    @Override
    public Object visitVariableExpr(Expr.Variable expr){
        return environment.get(expr.name);
    }

    private void checkNumberOperand(Token operator, Object operand){
        if (operand instanceof Double)return;
        throw new RuntimeError(operator, "Operator must be a number.");
    }

    private void checkNumberOperands(Token operator, Object left, Object right){
        if(left instanceof Double && right instanceof Double) return;

        throw new RuntimeError(operator, "Operands must be numbers.");
    }

    private boolean isTruthy(Object object){
        if (object ==null) return false;
        if(object instanceof Boolean) return (boolean)object;
        return true;
    }

    private boolean isEqual(Object a, Object b){
        if(a == null && b == null) return true;
        if(a ==null)return false;
        return a.equals(b);
    }

    private String stringify(Object object){
        if (object == null) return "nil";

        if (object instanceof Double){
            String text = object.toString();
            if (text.endsWith(".0")){
                text = text.substring(0, text.length()-2);
            }
            return text;
        }

        return object.toString();
    }

    @Override
    public Object visitBinaryExpr(Expr.Binary expr){
        Object left = evaluate(expr.left);
        Object right = evaluate(expr.right);

        switch(expr.operator.type){
            case GREATER:
                checkNumberOperands(expr.operator,left,right);
                return (double)left> (double)right;
            case GREATER_EQUAL:
                checkNumberOperands(expr.operator,left,right);
                return (double)left>=(double)right;
            case LESS:
                checkNumberOperands(expr.operator,left,right);
                return (double)left<(double)right;
            case LESS_EQUAL:
                checkNumberOperands(expr.operator,left,right);
                return (double)left<=(double)right;
            case BANG_EQUAL:
                return !isEqual(left,right);
            case EQUAL_EQUAL:
                return isEqual(left,right);
            case MINUS:
                checkNumberOperands(expr.operator,left,right);
                return (double)left - (double)right;
            case PLUS:
                if(left instanceof Double && right instanceof Double){
                    return (double)left + (double)right;
                }
                if(left instanceof String && right instanceof String){
                    return (String)left + (String)right;
                }
                throw new RuntimeError(expr.operator, "Operands must be two numbers or two strings.");
            case SLASH:
                checkNumberOperands(expr.operator,left,right);
                return (double)left / (double)right;
            case STAR:
                checkNumberOperands(expr.operator,left,right);
                return (double)left * (double)right;
        }

        return null;
    }

    @Override
    public Object visitCallExpr(Expr.Call expr){
        Object callee= evaluate(expr.callee);

        List<Object> arguments = new ArrayList<>();
        for(Expr argument : expr.arguments){
            arguments.add(evaluate(argument));
        }

        if(!(callee instanceof OUATCallable)){
            throw new RuntimeError(expr.paren, "Can only call functions and classes");
        }

        OUATCallable function = (OUATCallable) callee;
        if(arguments.size() != function.arity()){
            throw new RuntimeError(expr.paren, "Expected "+ function.arity()+
                    " arguments but got " + arguments.size()+".");
        }
        return function.call(this,arguments);
    }

    @Override
    public Boolean visitHasExpr(Expr.Has expr){
        return inventory.getOrDefault(expr.name.lexeme, 0) >= expr.number;
    }

    public void setCurrentSpace(Object currentSpace) {
        this.currentSpace = currentSpace;
    }
}
