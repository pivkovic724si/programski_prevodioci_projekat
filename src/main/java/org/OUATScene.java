package org;

import java.util.HashMap;
import java.util.Map;

class OUATScene {
    private final Environment environment;
    private final Stmt.Scene declaration;
    private final Map<String, OUATLocation> locations = new HashMap<>();
    private OUATLocation startLocation = null;

    OUATScene(Stmt.Scene declaration, Environment environment) {
        this.declaration = declaration;
        this.environment = environment;
        for(Stmt.Location location : declaration.locations){
            if(locations.containsKey(location.name.lexeme)){
                throw new RuntimeError(location.name,
                        "Location '"+location.name.lexeme + "' already exists within this scene.");
            }

            OUATLocation loc = new OUATLocation(location, new Environment(environment));
            if (startLocation == null) startLocation = loc;
            locations.put(location.name.lexeme,loc);

        }
    }

    @Override
    public String toString(){
        return "<sc "+ declaration.name.lexeme+ ">";
    }

    public void enter(Interpreter interpreter){

        interpreter.executeBlock(declaration.statements,environment);
        if(startLocation != null){
            startLocation.enter(interpreter);
        }

    }
}
