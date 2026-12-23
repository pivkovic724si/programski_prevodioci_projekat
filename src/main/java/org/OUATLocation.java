package org;

public class OUATLocation {
    private final Environment environment;
    private final Stmt.Location declaration;

    OUATLocation(Stmt.Location declaration, Environment environment) {
        this.declaration = declaration;
        this.environment = environment;
    }

    @Override
    public String toString(){
        return "<lc "+ declaration.name.lexeme+ ">";
    }

    public void enter(Interpreter interpreter){

        interpreter.executeBlock(declaration.body,environment);
    }
}
