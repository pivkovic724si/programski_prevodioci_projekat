package org;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    void resolve(List<Stmt> statements) {
        collectNames(statements);
        reportNames();
        for (Stmt stmt : statements) resolve(stmt);
        System.out.println("Semantic analysis done.");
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
            OUAT.error(node.name, "Scene '"+node.name.lexeme+"' already exists.");
            return;
        }
        SceneInfo scene= new SceneInfo(node);
        scenes.put(node.name.lexeme, scene);

        for(Stmt.Location locNode : node.locations){
            if(scene.locations.containsKey(locNode.name.lexeme)){
                OUAT.error(locNode.name,"Location '"+locNode.name.lexeme+"' already exists in scene '"+
                        node.name.lexeme+"'.");
                continue;
            }
            LocationInfo location = new LocationInfo(locNode, scene);
            scene.locations.put(locNode.name.lexeme, location);

            for(Stmt.Scenario sceneNode : locNode.scenarios){
                if(location.scenarios.containsKey(sceneNode.name.lexeme)){
                    OUAT.error(sceneNode.name, "Scenario '"+sceneNode.name.lexeme+"' already exists in location '"+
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
                OUAT.error(name,"State '"+name.lexeme+"' already exists.");
                continue;
            }
            states.put(name.lexeme,new StateInfo(name));
        }
    }

    @Override
    public Void visitSceneStmt(Stmt.Scene stmt) {
        report("> scene "+ stmt.name.lexeme);
        resolveAll(stmt.statements);
        resolveAll(stmt.locations);
        return null;
    }

    @Override
    public Void visitLocationStmt(Stmt.Location stmt) {
        report("> location "+stmt.name.lexeme);
        resolveAll(stmt.body);
        resolveAll(stmt.scenarios);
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
        if(stmt.condition!=null) resolve(stmt.condition);
        resolveAll(List.of(stmt.body));
        return null;
    }

    @Override
    public Void visitStatesStmt(Stmt.States stmt) {
        for(Expr initializer : stmt.initializers) resolve(initializer);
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
        resolve(stmt.condition);
        resolve(stmt.thenBranch);
        if(stmt.elseBranch!=null) resolve(stmt.elseBranch);
        return null;
    }

    @Override
    public Void visitPrintStmt(Stmt.Print stmt) {
        resolve(stmt.expression);
        return null;
    }

    @Override
    public Void visitAssignStmt(Stmt.Assign stmt) {
        resolve(stmt.value);
        return null;
    }

    @Override
    public Void visitStartStmt(Stmt.Start stmt) {
        return null;
    }

    @Override
    public Void visitGoStmt(Stmt.Go stmt) {
        return null;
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
        resolve(expr.left);
        resolve(expr.right);
        return none();
    }

    @Override
    public EnumSet<Type> visitLogicalExpr(Expr.Logical expr) {
        resolve(expr.left);
        resolve(expr.right);
        return none();
    }

    @Override
    public EnumSet<Type> visitUnaryExpr(Expr.Unary expr) {
        resolve(expr.right);
        return none();
    }

    @Override
    public EnumSet<Type> visitVariableExpr(Expr.Variable expr) {
        return none();
    }

    @Override
    public EnumSet<Type> visitLiteralExpr(Expr.Literal expr) {
        return none();
    }

    @Override
    public EnumSet<Type> visitGroupingExpr(Expr.Grouping expr) {
        return resolve(expr.expression);
    }

    @Override
    public EnumSet<Type> visitHasExpr(Expr.Has expr) {
        return none();
    }

    @Override
    public EnumSet<Type> visitCallExpr(Expr.Call expr) {
        resolve(expr.callee);
        for(Expr arg : expr.arguments) resolve(arg);
        return none();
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
        System.out.println(" ".repeat(depth) + line);
    }

    private static EnumSet<Type> none() {
        return EnumSet.noneOf(Type.class);
    }
    private int depth = 0;
}
