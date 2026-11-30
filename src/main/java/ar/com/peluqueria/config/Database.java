package ar.com.peluqueria.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

/** Crea el pool de conexiones. Reutilizar conexiones evita abrir una por cada request. */
public final class Database {

    private Database() {
    }

    public static HikariDataSource crearPool(AppConfig config) {
        HikariConfig hikari = new HikariConfig();
        hikari.setPoolName("peluqueria-pool");
        hikari.setJdbcUrl(config.dbUrl());
        hikari.setUsername(config.dbUsuario());
        hikari.setPassword(config.dbPassword());
        hikari.setMaximumPoolSize(10);
        return new HikariDataSource(hikari);
    }
}
