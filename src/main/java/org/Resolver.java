package org;

import java.util.*;

class Resolver implements Stmt.Visitor<Void>, Expr.Visitor<EnumSet<Resolver.Type>> {
    enum Type {NUMBER, STRING, BOOL, NIL}

    private static final class SceneInfo{
        final Stmt.Scene node;
        final Map<String, LocationInfo> locations = new LinkedHashMap<>();
        SceneInfo(Stmt.Scene node){this.node = node;}
    }

    private static final class LocationInfo{
        final Stmt.Location node;
        final SceneInfo scene;
        final Map<String, Stmt.Scenario> scenarios = new LinkedHashMap<>();
        LocationInfo(Stmt.Location node, SceneInfo scene){ this.node = node; this.scene = scene;}
    }

    private static final class StateInfo{
        final Token declaration;
        final EnumSet<Type> types = EnumSet.noneOf(Type.class);
        StateInfo(Token declaration){ this.declaration = declaration;}
    }

    private final Map<String, SceneInfo> scenes = new LinkedHashMap<>();
    private final Map<String, StateInfo> states = new LinkedHashMap<>();
    private SceneInfo currentScene = null;
    private LocationInfo currentLocation = null;

    private final Set<String> declaredSoFar = new HashSet<>();
    private boolean inStateInitializer = false;

    private boolean silent = false;
    private static final Map<String,Type> NATIVES = Map.of("clock",Type.NUMBER);


    private void error(Token token, String message){
        if(!silent) OUAT.error(token,message);
    }

    void resolve(List<Stmt> statements) {
        collectNames(statements);
        reportNames();
        silent=true;
        int before;
        do{
            before=totalTypes();
            runPass(statements);
        }while(totalTypes()!= before);
        silent=false;

        runPass(statements);
        System.out.println("Semantic analysis done.");
    }

    private int depth = 0;

    private void runPass(List<Stmt> statements){
        declaredSoFar.clear();
        currentScene= null;
        currentLocation = null;
        for(Stmt statement : statements){
            resolve(statement);
        }
    }

    private int totalTypes(){
        int total=0;
        for(StateInfo state: states.values()) total+=state.types.size();
        return total;
    }

    private void resolve(Stmt stmt) {
        stmt.accept(this);
    }

    private EnumSet<Type> resolve(Expr expr) {
        return expr.accept(this);
    }

    private void resolveAll(List<? extends Stmt> statements) {
        depth++;
        for (Stmt stmt : statements) resolve(stmt);
        depth--;
    }

    private void report(String line) {
        if(!silent) System.out.println(" ".repeat(depth)+line);
    }

    private static EnumSet<Type> of(Type type){
        return EnumSet.of(type);
    }

    private static String typeName(EnumSet<Type> types){
        if(types.isEmpty())return "?";
        StringBuilder sb = new StringBuilder();
        for(Type type : types){
            if(sb.length() > 0) sb.append(" | ");
            sb.append(type.name().toLowerCase());
        }
        return sb.toString();
    }

    private static EnumSet<Type> none() {
        return EnumSet.noneOf(Type.class);
    }


    private void reportNames(){
        report("States: "+(states.isEmpty()?
                "(none)": String.join(", ", states.keySet())));
        for(SceneInfo scene: scenes.values()){
            report("scena "+scene.node.name.lexeme);
            for(LocationInfo location: scene.locations.values()){
                report(" location "+location.node.name.lexeme+
                        ": scenarios "+String.join(", ", location.scenarios.keySet()));
            }
        }
    }

    private void collectNames(List<Stmt> statements){
        for (Stmt stmt : statements){
            if(stmt instanceof Stmt.Scene scene) collectScene(scene);
            else if(stmt instanceof Stmt.States state) collectStates(state);
        }
    }

    private void collectScene(Stmt.Scene node){
        if(scenes.containsKey(node.name.lexeme)){
            error(node.name, "Scene '"+node.name.lexeme+"' already exists.");
            return;
        }
        SceneInfo scene= new SceneInfo(node);
        scenes.put(node.name.lexeme, scene);

        for(Stmt.Location locNode : node.locations){
            if(scene.locations.containsKey(locNode.name.lexeme)){
                error(locNode.name,"Location '"+locNode.name.lexeme+"' already exists in scene '"+
                        node.name.lexeme+"'.");
                continue;
            }
            LocationInfo location = new LocationInfo(locNode, scene);
            scene.locations.put(locNode.name.lexeme, location);

            for(Stmt.Scenario sceneNode : locNode.scenarios){
                if(location.scenarios.containsKey(sceneNode.name.lexeme)){
                    error(sceneNode.name, "Scenario '"+sceneNode.name.lexeme+"' already exists in location '"+
                            locNode.name.lexeme+"'.");
                    continue;
                }
                location.scenarios.put(sceneNode.name.lexeme,sceneNode);
            }
        }
    }

    private void collectStates(Stmt.States state){
        for(Token name: state.names){
            if(states.containsKey(name.lexeme)){
                error(name,"State '"+name.lexeme+"' already exists.");
                continue;
            }
            states.put(name.lexeme,new StateInfo(name));
        }
    }

    @Override
    public Void visitSceneStmt(Stmt.Scene stmt) {
        report("> scene "+ stmt.name.lexeme);
        SceneInfo enclosing = currentScene;
        currentScene = scenes.get(stmt.name.lexeme);
        try{
            resolveAll(stmt.statements);
            resolveAll(stmt.locations);
        }
        finally{
            currentScene = enclosing;
        }
        return null;
    }

    @Override
    public Void visitLocationStmt(Stmt.Location stmt) {
        report("> location "+stmt.name.lexeme);
        LocationInfo enclosing = currentLocation;
        currentLocation = currentScene.locations.get(stmt.name.lexeme);
        try{
            resolveAll(stmt.body);
            resolveAll(stmt.scenarios);
        }
        finally{
            currentLocation = enclosing;
        }
        return null;
    }

    @Override
    public Void visitScenarioStmt(Stmt.Scenario stmt) {
        report("> scenario "+stmt.name.lexeme);
        resolveAll(stmt.body);
        return null;
    }

    @Override
    public Void visitChoiceStmt(Stmt.Choice stmt) {
        report("> choice \""+stmt.name.literal +"\"");
        if(stmt.condition!=null) report("condition: "+typeName(resolve(stmt.condition)));
        resolveAll(List.of(stmt.body));
        return null;
    }

    private void checkState(Token name){
        if(!states.containsKey(name.lexeme)){
            error(name,"Undefined state '"+name.lexeme+"'.");
            return;
        }
        if(inStateInitializer && !declaredSoFar.contains(name.lexeme)){
            error(name,"State '"+name.lexeme+"' is used before it is declared.");
            return;
        }
        report(name.lexeme+" -> state from line "+states.get(name.lexeme).declaration.line);
    }

    @Override
    public Void visitStatesStmt(Stmt.States stmt) {
        for(int i =0;i < stmt.names.size();i++){
            Token name =stmt.names.get(i);
            EnumSet<Type> value;
            inStateInitializer = true;
            try{
                value = resolve(stmt.initializers.get(i));
            }
            finally{
                inStateInitializer = false;
            }
            declaredSoFar.add(name.lexeme);
            StateInfo state= states.get(name.lexeme);
            state.types.addAll(value);
            report("state "+name.lexeme + ": "+typeName(state.types)+" (line "+stmt.names.get(i).line+")");
        }
        return null;
    }

    @Override
    public Void visitInventoryStmt(Stmt.Inventory stmt) {
        return null;
    }

    @Override
    public Void visitBlockStmt(Stmt.Block stmt) {
        for(Stmt inner : stmt.statements) resolve(inner);
        return null;
    }

    @Override
    public Void visitIfStmt(Stmt.If stmt) {
        report("if condition: "+typeName(resolve(stmt.condition)));
        resolve(stmt.thenBranch);
        if(stmt.elseBranch!=null) resolve(stmt.elseBranch);
        return null;
    }

    @Override
    public Void visitPrintStmt(Stmt.Print stmt) {
        report("text: "+typeName(resolve(stmt.expression)));
        return null;
    }

    @Override
    public Void visitAssignStmt(Stmt.Assign stmt) {
        checkState(stmt.name);
        EnumSet<Type> value =resolve(stmt.value);
        StateInfo state= states.get(stmt.name.lexeme);
        if(state !=null) state.types.addAll(value);
        report(stmt.name.lexeme+" = "+typeName(value));
        return null;
    }

    @Override
    public Void visitStartStmt(Stmt.Start stmt) {
        String place = stmt.place.lexeme;
        switch(stmt.name.type){
            case SCENE:
                if(!scenes.containsKey(place)) error(stmt.place,"Can't find scene '"+place+"'.");
                else report("start scene -> "+place);
                break;
            case LOCATION:
                if(!currentScene.locations.containsKey(place)){
                    error(stmt.place,"Scene '"+currentScene.node.name.lexeme +"' has no location '" +place +"'.");
                }
                else
                    report("start location -> "+currentScene.node.name.lexeme+"."+place);
                break;
            case SCENARIO:
                if(!currentLocation.scenarios.containsKey(place)){
                    error(stmt.place,"Location '"+currentLocation.node.name.lexeme+"' has no scenario '" +place +"'.");
                }
                else report("start scenario -> "+ fullName(currentLocation) + "."+place);
                break;
            default:break;
        }
        return null;
    }

    @Override
    public Void visitGoStmt(Stmt.Go stmt) {
        Token first = stmt.arguments.get(0);
        if(first.type == TokenType.END || first.type == TokenType.PREV){
            report("go "+first.lexeme);
            return null;
        }
        String target = resolvePath(stmt.arguments);
        if(target != null) report("go "+pathText(stmt.arguments)+" -> "+target);
        return null;
    }

    private String resolvePath(List<Token> path){
        Token first = path.get(0);
        if(currentLocation.scenarios.containsKey(first.lexeme)){
            if(path.size() >1){
                error(path.get(1),"'"+first.lexeme+"' is a scenario, it has no children.");
                return null;
            }
            return fullName(currentLocation) + "."+first.lexeme + " (scenario)";
        }
        if(currentScene.locations.containsKey(first.lexeme)){
            return descendLocation(currentScene.locations.get(first.lexeme),path,1);
        }
        if(scenes.containsKey(first.lexeme)){
            return descendScene(scenes.get(first.lexeme),path,1);
        }
        error(first,"Can't find '" +first.lexeme +"'.");
        return null;
    }

    private String descendScene(SceneInfo scene,List<Token> path,int i){
        if( i== path.size()) return scene.node.name.lexeme+" (scene)";
        Token name = path.get(i);
        LocationInfo location= scene.locations.get(name.lexeme);
        if(location == null){
            error(name, "Scene '"+scene.node.name.lexeme +"'has no location '"+ name.lexeme +"'.");
            return null;
        }
        return descendLocation(location,path,i+1);
    }

    private String descendLocation(LocationInfo location,List<Token> path,int i){
        if(i == path.size()) return fullName(location) +" (location)";
        Token name = path.get(i);
        if(!location.scenarios.containsKey(name.lexeme)){
            error(name, "Location '" +location.node.name.lexeme +"' has no scenario '"+name.lexeme +"'.");
            return null;
        }
        if (i + 1 < path.size()) {
            error(path.get(i+1),"'" +name.lexeme +"' is a scenario, it has no children.");
            return null;
        }
        return fullName(location) +"."+name.lexeme+" (scenario)";
    }
    private String fullName(LocationInfo location){
        return location.scene.node.name.lexeme +"." +location.node.name.lexeme;
    }

    private String pathText(List<Token> path){
        StringBuilder sb = new StringBuilder();
        for(int i=0;i<path.size();i++){
            if(i>0) sb.append(".");
            sb.append(path.get(i).lexeme);
        }
        return sb.toString();
    }

    @Override
    public Void visitAddStmt(Stmt.Add stmt) {
        return null;
    }

    @Override
    public Void visitRemoveStmt(Stmt.Remove stmt) {
        return null;
    }

    @Override
    public EnumSet<Type> visitBinaryExpr(Expr.Binary expr) {
        EnumSet<Type> left = resolve(expr.left);
        EnumSet<Type> right = resolve(expr.right);
        EnumSet<Type> result;

        switch(expr.operator.type){
            case MINUS,STAR,SLASH:
                requireNumbers(expr.operator,left,right);
                result = of(Type.NUMBER);
                break;
            case GREATER,GREATER_EQUAL,LESS,LESS_EQUAL:
                requireNumbers(expr.operator,left,right);
                result= of(Type.BOOL);
                break;
            case PLUS:
                result=none();
                if(left.contains(Type.STRING) || right.contains(Type.STRING)) result.add(Type.STRING);
                if(left.contains(Type.NUMBER) && right.contains(Type.NUMBER)) result.add(Type.NUMBER);
                if(result.isEmpty() && !left.isEmpty() && !right.isEmpty()){
                    error(expr.operator, "Operator '+' expects two numbers or at least one string, but got"+
                            typeName(left) +" and "+typeName(right)+".");
                }
                break;
            default:
                result = of(Type.BOOL);

        }
        report(typeName(left) +" "+expr.operator.lexeme+" "+typeName(right)+ " -> " +typeName(result));
        return result;
    }

    private void requireNumbers(Token operator, EnumSet<Type> left, EnumSet<Type> right) {
        if ((!left.isEmpty() && !left.contains(Type.NUMBER)) || (!right.isEmpty() && !right.contains(Type.NUMBER))) {
            error(operator, "Operator '" + operator.lexeme + "' expects numbers, but got " +
                    typeName(left) + " and " + typeName(right) + ".");
        }
    }

    @Override
    public EnumSet<Type> visitLogicalExpr(Expr.Logical expr) {
        EnumSet<Type> left = resolve(expr.left);
        EnumSet<Type> right = resolve(expr.right);
        EnumSet<Type> result = none();
        result.addAll(left);
        result.addAll(right);
        report(typeName(left)+" "+expr.operator.lexeme+" "+typeName(right)+ " -> " +typeName(result));
        return result;
    }

    @Override
    public EnumSet<Type> visitUnaryExpr(Expr.Unary expr) {
        EnumSet<Type> right = resolve(expr.right);
        if(expr.operator.type== TokenType.BANG){
            report("!"+typeName(right)+" -> bool");
            return of(Type.BOOL);
        }
        if(!right.isEmpty() && !right.contains(Type.NUMBER)){
            error(expr.operator, "Operator '-' expects a number, but got "+typeName(right)+".");
        }
        report("-"+typeName(right)+" -> number");
        return of(Type.NUMBER);
    }

    @Override
    public EnumSet<Type> visitVariableExpr(Expr.Variable expr) {
        checkState(expr.name);
        StateInfo state = states.get(expr.name.lexeme);
        return state == null ? none() : EnumSet.copyOf(state.types.isEmpty() ? none() : state.types);
    }

    @Override
    public EnumSet<Type> visitLiteralExpr(Expr.Literal expr) {
        if(expr.value == null) return of(Type.NIL);
        if(expr.value instanceof Double) return of(Type.NUMBER);
        if(expr.value instanceof String) return of(Type.STRING);
        return of(Type.BOOL);
    }

    @Override
    public EnumSet<Type> visitGroupingExpr(Expr.Grouping expr) {
        return resolve(expr.expression);
    }

    @Override
    public EnumSet<Type> visitHasExpr(Expr.Has expr) {
        report("has "+expr.name.lexeme +": bool");
        return of(Type.BOOL);
    }

    @Override
    public EnumSet<Type> visitCallExpr(Expr.Call expr) {
        for(Expr argument: expr.arguments) resolve(argument);
        if(expr.callee instanceof Expr.Variable variable && NATIVES.containsKey(variable.name.lexeme)){
           Type result = NATIVES.get(variable.name.lexeme);
            report("call "+variable.name.lexeme+"() -> "+result.name().toLowerCase());
        return of(result);
        }
        error(expr.paren,"Can only call built in functions. (for now)");
        return none();
    }




}
