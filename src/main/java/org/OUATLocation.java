package org;

import java.util.HashMap;
import java.util.Map;

class OUATLocation {
    private final Environment environment;
    private final Stmt.Location declaration;
    private final Map<String, OUATScenario> scenarios = new HashMap<>();
    private final OUATScene parent;
    private OUATScenario defaultStartScenario = null;
    private OUATScenario startScenario = null;

    OUATLocation(Stmt.Location declaration, Environment environment,OUATScene parent) {
        this.declaration = declaration;
        this.environment = environment;
        this.parent = parent;
        for(Stmt.Scenario scenario : declaration.scenarios){
            if(scenarios.containsKey(scenario.name.lexeme)){
                throw new RuntimeError(scenario.name,
                        "Scenario '"+scenario.name.lexeme + "' already exists within this location.");
            }

            OUATScenario scen = new OUATScenario(scenario, environment, this);
            if (defaultStartScenario == null) defaultStartScenario = scen;
            scenarios.put(scenario.name.lexeme,scen);

        }
    }



    public void runStatements(Interpreter interpreter){
        startScenario = defaultStartScenario;
        interpreter.setCurrentSpace(this);
        try{
            interpreter.executeBlock(declaration.body,environment);
        }
        finally{
            interpreter.setCurrentSpace(null);
        }

    }
    public OUATScenario getStartScenario(){
        return startScenario;
    }

    public void setStartScenario(OUATScenario startScenario) {
        this.startScenario = startScenario;
    }

    public Map<String, OUATScenario> getScenarios() {
        return scenarios;
    }

    public Stmt.Location getDeclaration() {
        return declaration;
    }

    public OUATScene getParent() {
        return parent;
    }
    @Override
    public String toString(){
        return "<lc "+ declaration.name.lexeme+ ">";
    }
}
