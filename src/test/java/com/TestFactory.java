package com;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

public enum TestFactory {
    INSTANCE;

    public static String uniqueSuffix() {
        return Long.toHexString(System.nanoTime());
    }

    private final Object lock = new Object();

    private PostgreSQLContainer postgres;

    public PostgreSQLContainer getPostgres() {
        if (this.postgres == null) {
            synchronized (this.lock) {
                if (this.postgres == null) {
                    var postgres = new PostgreSQLContainer("postgres:latest")
                            .withDatabaseName("fincare")
                            .withCopyToContainer(MountableFile.forHostPath("./init.sql"),
                                    "/docker-entrypoint-initdb.d/init.sql");
                    postgres.start();
                    this.postgres = postgres;
                }
            }
        }

        return this.postgres;
    }
}
