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

            OUATLocation loc = new OUATLocation(location, new Environment(environment),this);
            if (startLocation == null) startLocation = loc;
            locations.put(location.name.lexeme,loc);

        }
    }

    public void runStatements(Interpreter interpreter){
        interpreter.setCurrentSpace(this);
        interpreter.executeBlock(declaration.statements,environment);
    }
    public OUATLocation getStartLocation(){
        return startLocation;
    }

    public void setStartLocation(OUATLocation startLocation) {
        this.startLocation = startLocation;
    }

    public Map<String, OUATLocation> getLocations() {
        return locations;
    }

    public Stmt.Scene getDeclaration() {
        return declaration;
    }

    @Override
    public String toString(){
        return "<sc "+ declaration.name.lexeme+ ">";
    }

}
