package br.com.leaosomogyi.lkd.injecaodependencia.lifetime;

import java.util.UUID;

/** Gera o "id" de uma sonda: os 8 primeiros caracteres hex (minúsculos) de um UUID novo. */
final class ProbeIds {

    private ProbeIds() {
    }

    static String newId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
