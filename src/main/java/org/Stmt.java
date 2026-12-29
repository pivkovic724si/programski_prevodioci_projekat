package org;

import java.util.*;

abstract class Stmt{
    interface Visitor<R> {
    R visitIfStmt(If stmt);
    R visitSceneStmt(Scene stmt);
    R visitLocationStmt(Location stmt);
    R visitScenarioStmt(Scenario stmt);
    R visitChoiceStmt(Choice stmt);
    R visitStatesStmt(States stmt);
    R visitInventoryStmt(Inventory stmt);
    R visitBlockStmt(Block stmt);
    R visitExpressionStmt(Expression stmt);
    R visitFunctionStmt(Function stmt);
    R visitPrintStmt(Print stmt);
    R visitStartStmt(Start stmt);
    R visitGoStmt(Go stmt);
    R visitAddStmt(Add stmt);
    R visitRemoveStmt(Remove stmt);
    R visitVarStmt(Var stmt);
    }
    static class If extends Stmt {
    If(Expr condition, Stmt thenBranch, Stmt elseBranch) {
    this.condition = condition;
    this.thenBranch = thenBranch;
    this.elseBranch = elseBranch;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitIfStmt(this);
    }

    final Expr condition;
    final Stmt thenBranch;
    final Stmt elseBranch;
 }
    static class Scene extends Stmt {
    Scene(Token name, List<Stmt> statements, List<Stmt.Location> locations) {
    this.name = name;
    this.statements = statements;
    this.locations = locations;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitSceneStmt(this);
    }

    final Token name;
    final List<Stmt> statements;
    final List<Stmt.Location> locations;
 }
    static class Location extends Stmt {
    Location(Token name, List<Stmt> body, List<Stmt.Scenario> scenarios) {
    this.name = name;
    this.body = body;
    this.scenarios = scenarios;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitLocationStmt(this);
    }

    final Token name;
    final List<Stmt> body;
    final List<Stmt.Scenario> scenarios;
 }
    static class Scenario extends Stmt {
    Scenario(Token name, List<Stmt> body) {
    this.name = name;
    this.body = body;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitScenarioStmt(this);
    }

    final Token name;
    final List<Stmt> body;
 }
    static class Choice extends Stmt {
    Choice(Token name, Stmt body, Expr condition) {
    this.name = name;
    this.body = body;
    this.condition = condition;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitChoiceStmt(this);
    }

    final Token name;
    final Stmt body;
    final Expr condition;
 }
    static class States extends Stmt {
    States(List<Token> names, List<Expr> initializers) {
    this.names = names;
    this.initializers = initializers;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitStatesStmt(this);
    }

    final List<Token> names;
    final List<Expr> initializers;
 }
    static class Inventory extends Stmt {
    Inventory(Map<String,Integer> items) {
    this.items = items;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitInventoryStmt(this);
    }

    final Map<String,Integer> items;
 }
    static class Block extends Stmt {
    Block(List<Stmt> statements) {
    this.statements = statements;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitBlockStmt(this);
    }

    final List<Stmt> statements;
 }
    static class Expression extends Stmt {
    Expression(Expr expression) {
    this.expression = expression;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitExpressionStmt(this);
    }

    final Expr expression;
 }
    static class Function extends Stmt {
    Function(Token name, List<Token> params, List<Stmt> body) {
    this.name = name;
    this.params = params;
    this.body = body;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitFunctionStmt(this);
    }

    final Token name;
    final List<Token> params;
    final List<Stmt> body;
 }
    static class Print extends Stmt {
    Print(Expr expression) {
    this.expression = expression;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitPrintStmt(this);
    }

    final Expr expression;
 }
    static class Start extends Stmt {
    Start(Token name, Token place) {
    this.name = name;
    this.place = place;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitStartStmt(this);
    }

    final Token name;
    final Token place;
 }
    static class Go extends Stmt {
    Go(Token keyword, List<Token> arguments) {
    this.keyword = keyword;
    this.arguments = arguments;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitGoStmt(this);
    }

    final Token keyword;
    final List<Token> arguments;
 }
    static class Add extends Stmt {
    Add(Map<String,Integer> items) {
    this.items = items;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitAddStmt(this);
    }

    final Map<String,Integer> items;
 }
    static class Remove extends Stmt {
    Remove(Map<String,Integer> items) {
    this.items = items;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitRemoveStmt(this);
    }

    final Map<String,Integer> items;
 }
    static class Var extends Stmt {
    Var(Token name, Expr initializer) {
    this.name = name;
    this.initializer = initializer;
    }

    @Override
    <R> R accept(Visitor<R> visitor) {
        return visitor.visitVarStmt(this);
    }

    final Token name;
    final Expr initializer;
 }

    abstract <R> R accept(Visitor<R> visitor);
}

