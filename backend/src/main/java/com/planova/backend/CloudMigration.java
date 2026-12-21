package com.planova.backend;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.flywaydb.core.Flyway;

public final class CloudMigration {
    private static String git(String... args) throws Exception {
        var command = new java.util.ArrayList<>(java.util.List.of("git"));
        command.addAll(Arrays.asList(args));
        var p = new ProcessBuilder(command).start();
        String result = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        DatabasePolicy.require(p.waitFor() == 0);
        return result;
    }

    private static String integrationHead() throws Exception {
        DatabasePolicy.require(git("branch","--show-current").equals("develop"));
        DatabasePolicy.require(git("status","--porcelain","--untracked-files=all").isEmpty());
        String head = git("rev-parse","HEAD");
        DatabasePolicy.require(git("ls-remote","--exit-code","origin","refs/heads/develop")
                .equals(head + "\trefs/heads/develop"));
        DatabasePolicy.require(git("ls-files","--others","--ignored","--exclude-standard",
                "src/main/resources/db/migration").isEmpty());
        return head;
    }

    public static void main(String[] args) {
        try (var pool = DatabasePolicy.pool("dev", System.getenv("CLOUD_DB_URL"),
                System.getenv("CLOUD_DB_USERNAME"), System.getenv("CLOUD_DB_PASSWORD"),
                System.getenv("CLOUD_DB_SSL_ROOT_CERT"))) {
            pool.addDataSourceProperty("readOnlyMode", "always");
            // Flyway can request a second metadata connection while holding the first.
            pool.setMinimumIdle(0);
            pool.setMaximumPoolSize(2);
            pool.setReadOnly(true);
            try (var connection = pool.getConnection(); var statement = connection.createStatement();
                 var result = statement.executeQuery("show transaction_read_only")) {
                DatabasePolicy.require(result.next() && "on".equals(result.getString(1)));
                System.out.println("Read-only session verified");
            }
            var flyway = Flyway.configure().dataSource(pool).locations("filesystem:src/main/resources/db/migration")
                    .cleanDisabled(true).baselineOnMigrate(false).validateOnMigrate(true)
                    .ignoreMigrationPatterns("*:pending").load();
            var info = flyway.info();
            DatabasePolicy.require(info.current() != null);
            flyway.validate();
            System.out.println("Current " + info.current().getVersion());
            var pending = info.pending();
            System.out.println("Validated history, pending count " + pending.length);
            for (var m : pending) System.out.println("Pending " + m.getScript() + " checksum " + m.getChecksum());
            if (pending.length == 0 || !Arrays.equals(args, new String[]{"apply"})) return;
            String head = integrationHead();
            DatabasePolicy.require(System.console() != null && ("APPLY " + head).equals(
                    System.console().readLine("Type APPLY %s to approve listed migrations: ", head)));
            DatabasePolicy.require(head.equals(integrationHead()));
            try (var writer = DatabasePolicy.pool("dev", System.getenv("CLOUD_DB_URL"),
                    System.getenv("CLOUD_DB_USERNAME"), System.getenv("CLOUD_DB_PASSWORD"),
                    System.getenv("CLOUD_DB_SSL_ROOT_CERT"))) {
                var approved = Flyway.configure().dataSource(writer).locations("filesystem:src/main/resources/db/migration")
                        .cleanDisabled(true).baselineOnMigrate(false).validateOnMigrate(true).load();
                var actual = approved.info().pending();
                DatabasePolicy.require(actual.length == pending.length);
                for (int i=0; i<actual.length; i++) {
                    DatabasePolicy.require(actual[i].getScript().equals(pending[i].getScript())
                            && java.util.Objects.equals(actual[i].getChecksum(), pending[i].getChecksum()));
                }
                approved.migrate();
                approved.validate();
            }
        } catch (Exception failure) {
            Throwable cause = failure;
            while (cause.getCause() != null && cause != cause.getCause()) cause = cause.getCause();
            System.err.println("Migration stopped (" + cause.getClass().getSimpleName()
                    + "). Check TLS, history, Git state and confirmation.");
            System.exit(1);
        }
    }
}
