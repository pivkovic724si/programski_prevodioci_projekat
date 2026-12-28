package org;

import java.util.ArrayList;
import java.util.List;

class Go extends RuntimeException {
    final List<Token> arguments;

    public Go(List<Token> arguments){
        super(null,null,false,false);
        this.arguments = arguments;
    }
}
