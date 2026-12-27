package org;

import java.util.HashMap;
import java.util.Map;

class OUATLocation {
    private final Environment environment;
    private final Stmt.Location declaration;
    private final Map<String, OUATScenario> scenarios = new HashMap<>();
    private OUATScenario startScenario = null;

    OUATLocation(Stmt.Location declaration, Environment environment) {
        this.declaration = declaration;
        this.environment = environment;
        for(Stmt.Scenario scenario : declaration.scenarios){
            if(scenarios.containsKey(scenario.name.lexeme)){
                throw new RuntimeError(scenario.name,
                        "Scenario '"+scenario.name.lexeme + "' already exists within this location.");
            }

            OUATScenario scen = new OUATScenario(scenario, environment);
            if (startScenario == null) startScenario = scen;
            scenarios.put(scenario.name.lexeme,scen);

        }
    }

    @Override
    public String toString(){
        return "<lc "+ declaration.name.lexeme+ ">";
    }

    public void enter(Interpreter interpreter){

        interpreter.executeBlock(declaration.body,environment);
        if(startScenario != null){
            interpreter.executeScenario(startScenario);
        }

    }
}
