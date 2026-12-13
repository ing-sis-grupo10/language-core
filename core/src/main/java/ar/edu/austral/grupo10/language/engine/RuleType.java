package ar.edu.austral.grupo10.language.engine;

/** Tipo del valor de una regla. Define qué valores acepta y cómo la muestra un cliente. */
public enum RuleType {
    /** Sin valor: la regla solo se activa o desactiva. */
    FLAG,
    /** {@code true} o {@code false}. */
    BOOLEAN,
    /** Número entero. */
    NUMBER,
    /** Uno de los valores de {@code options}. */
    ENUM
}
