package org;

import java.util.List;

interface OUATCallable {
    int arity();
    Object call(Interpreter interpreter, List<Object> arguments);

}
