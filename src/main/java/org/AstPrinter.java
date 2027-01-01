package org;

import java.util.List;
import java.util.Map;

public class AstPrinter implements Expr.Visitor<String>, Stmt.Visitor<String> {

    String print(List<Stmt> statements) {
        StringBuilder sb = new StringBuilder();
        for(Stmt stmt: statements){
            sb.append(stmt.accept(this)).append("\n");
        }
        return sb.toString();
    }

    private int depth=0;

    @Override
    public String visitSceneStmt(Stmt.Scene stmt){
        return "(scene " + stmt.name.lexeme +children(stmt.statements)+children(stmt.locations)+")";
    }

    @Override
    public String visitLocationStmt(Stmt.Location stmt){
        return "(location " + stmt.name.lexeme +children(stmt.body)+children(stmt.scenarios)+")";
    }

    @Override
    public String visitScenarioStmt(Stmt.Scenario stmt){
        return "(scenario "+stmt.name.lexeme + children(stmt.body) +")";
    }

    @Override
    public String visitChoiceStmt(Stmt.Choice stmt){
        String condition = (stmt.condition == null) ? "" : " if " + stmt.condition.accept(this);
        return "(choice \""+ stmt.name.literal + "\"" +condition + child(stmt.body)+")";
    }

    @Override
    public String visitStatesStmt(Stmt.States stmt){
        StringBuilder sb = new StringBuilder("(states");
        for(int i = 0;i< stmt.names.size();i++){
            sb.append(" ").append(stmt.names.get(i).lexeme)
                    .append("=").append(stmt.initializers.get(i).accept(this));
        }
        sb.append(")");
        return sb.toString();
    }

    @Override
    public String visitInventoryStmt(Stmt.Inventory stmt){
        return "(inventory"+items(stmt.items)+ ")";
    }

    @Override
    public String visitBlockStmt(Stmt.Block stmt){
        return "(block" +children(stmt.statements)+")";
    }

    @Override
    public String visitIfStmt(Stmt.If stmt) {
        StringBuilder builder = new StringBuilder();
        builder.append("(if ").append(stmt.condition.accept(this));
        builder.append(child(stmt.thenBranch));
        if (stmt.elseBranch != null) {
            builder.append("\n").append(indent()).append("else");
            builder.append(child(stmt.elseBranch));
        }
        builder.append(")");
        return builder.toString();
    }

    @Override
    public String visitPrintStmt(Stmt.Print stmt) {
        return parenthesize("text",stmt.expression);
    }

    @Override
    public String visitAssignStmt(Stmt.Assign stmt) {
        return "(= "+stmt.name.lexeme + " "+ stmt.value.accept(this)+")";
    }

    @Override
    public String visitStartStmt(Stmt.Start stmt) {
        return "(start "+ stmt.name.lexeme +" " +stmt.place.lexeme+")";
    }

    @Override
    public String visitGoStmt(Stmt.Go stmt) {
        StringBuilder sb = new StringBuilder();
        for(int i = 0;i<stmt.arguments.size();i++){
            if(i>0) sb.append(".");
            sb.append(stmt.arguments.get(i).lexeme);
        }
        return "(go "+ sb.toString() + ")";
    }

    @Override
    public String visitAddStmt(Stmt.Add stmt) {
        return "(add"+items(stmt.items)+")";
    }

    @Override
    public String visitRemoveStmt(Stmt.Remove stmt) {
        return "(remove"+items(stmt.items)+")";
    }


    @Override
    public String visitBinaryExpr(Expr.Binary expr) {
        return parenthesize(expr.operator.lexeme, expr.left, expr.right);
    }

    @Override
    public String visitCallExpr(Expr.Call expr) {
        StringBuilder builder = new StringBuilder();
        builder.append("(call ").append(expr.callee.accept(this));
        for (Expr argument : expr.arguments) {
            builder.append(" ").append(argument.accept(this));
        }
        builder.append(")");
        return builder.toString();
    }

    @Override
    public String visitGroupingExpr(Expr.Grouping expr) {
        return parenthesize("group", expr.expression);
    }

    @Override
    public String visitLiteralExpr(Expr.Literal expr) {
        if (expr.value == null) return "nil";
        return expr.value.toString();
    }

    @Override
    public String visitLogicalExpr(Expr.Logical expr){
        return parenthesize(expr.operator.lexeme,expr.left,expr.right);
    }

    @Override
    public String visitUnaryExpr(Expr.Unary expr) {
        return parenthesize(expr.operator.lexeme, expr.right);
    }

    @Override
    public String visitVariableExpr(Expr.Variable expr) {
        return expr.name.lexeme;
    }

    @Override
    public String visitHasExpr(Expr.Has expr) {
        return "(has "+expr.name.lexeme+" "+ expr.number+")";
    }

    private String parenthesize(String name, Expr... exprs) {
        StringBuilder builder = new StringBuilder();
        builder.append("(").append(name);
        for (Expr expr : exprs) {
            builder.append(" ").append(expr.accept(this));
        }
        builder.append(")");
        return builder.toString();
    }

    private String indent(){
        return " ".repeat(depth);
    }

    private String child(Stmt stmt){
        depth++;
        try{
            return "\n"+ indent()+stmt.accept(this);
        }
        finally{
            depth--;
        }
    }

    private String children(List<? extends Stmt> stmts){
        StringBuilder sb = new StringBuilder();
        for(Stmt stmt: stmts) sb.append(child(stmt));
        return sb.toString();
    }

    private String items(Map<String,Integer> items){
        StringBuilder sb = new StringBuilder();
        for(Map.Entry<String,Integer> entry: items.entrySet()){
            sb.append(" ").append(entry.getKey()).append("(").append(entry.getValue()).append(")");
        }
        return sb.toString();
    }

}
