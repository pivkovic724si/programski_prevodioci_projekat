package org;

import java.util.HashMap;
import java.util.Map;

class OUATScenario {

    private final Environment environment;
    private final Stmt.Scenario declaration;


    OUATScenario(Stmt.Scenario declaration, Environment environment) {
        this.declaration = declaration;
        this.environment = environment;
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
}
