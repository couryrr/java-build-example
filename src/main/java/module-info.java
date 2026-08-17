module build_example {
    opens github.couryrr.build_example to spring.core, spring.beans, spring.context;

    exports github.couryrr.build_example;

    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires spring.web;
    requires spring.context;
    requires spring.beans;
    requires spring.core;
    requires tools.jackson.databind;
    requires com.fasterxml.jackson.annotation;
    requires tools.jackson.core;
}