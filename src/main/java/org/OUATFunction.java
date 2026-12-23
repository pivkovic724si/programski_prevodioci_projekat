package org;

import java.util.List;

class OUATFunction implements OUATCallable{
    private final Stmt.Function declaration;
    OUATFunction(Stmt.Function declaration){
        this.declaration = declaration;
    }

    @Override
    public String toString(){
        return "<fn "+ declaration.name.lexeme+ ">";
    }

    @Override
    public int arity(){
        return declaration.params.size();
    }

    @Override
    public Object call(Interpreter interpreter, List<Object> arguments){
        Environment environment = new Environment(interpreter.globals);
        for(int i=0; i<declaration.params.size();i++){
            environment.define(declaration.params.get(i).lexeme, arguments.get(i));
        }

        interpreter.executeBlock(declaration.body,environment);
        return null;
    }
}
