package pe.coopac.pasarela.gateway;

import java.util.Set;

/** La persona conectada. Sale solo del JWT ya validado, nunca de los argumentos. */
public record Caller(String subject, Set<String> roles, String agency) {}
