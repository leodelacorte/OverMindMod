package com.modtek.datacenter.os;

/** Ultimo estado recebido do servidor (lido pela tela do Monitor; so tem dados no cliente). */
public final class OsClientCache {
    private OsClientCache() {}

    public static volatile OsState state = OsState.empty();
}
