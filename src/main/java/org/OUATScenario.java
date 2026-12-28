package org;

import java.util.HashMap;
import java.util.Map;

class OUATScenario {

    private final Environment environment;
    private final  Stmt.Scenario declaration;
    private final OUATLocation parent;

    OUATScenario(Stmt.Scenario declaration, Environment environment, OUATLocation parent) {
        this.declaration = declaration;
        this.environment = environment;
        this.parent = parent;
    }

    @Override
    public String toString(){
        return "<sco "+ declaration.name.lexeme+ ">";
    }

    public void enter(Interpreter interpreter){
        interpreter.emptyChoices();
        interpreter.executeBlock(declaration.body,environment);
    }

    public Environment getEnvironment() {
        return environment;
    }
    public OUATLocation getParent() {
        return parent;
    }

    public Stmt.Scenario getDeclaration() {
        return declaration;
    }
}
