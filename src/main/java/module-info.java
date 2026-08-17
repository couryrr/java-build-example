module build_example {
    opens github.couryrr.build_example to spring.core, spring.beans, spring.context, spring.jdbc;

    exports github.couryrr.build_example;

    requires org.slf4j;
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires spring.beans;
    requires spring.context;
    requires spring.core;
    requires spring.jdbc;
    requires spring.web;
    requires tools.jackson.databind;
    requires com.fasterxml.jackson.annotation;
    requires tools.jackson.core;
}