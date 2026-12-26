package com.minos.cli;

import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.LazyApplication;
import com.minos.application.MinosApplication;
import com.minos.application.diagnostics.InternalFailureReporter;
import com.minos.application.WslIndexingWorker;
import com.minos.diagnostics.PublicErrorMessages;
import com.minos.diagnostics.StorageOpenFailure;
import com.minos.output.TerminalText;
import com.minos.runtime.MinosVersion;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

/** System entry point of MINOS. */
public final class MinosLauncher {

    public static final String VERSION = MinosVersion.current();
    public static final String HOME_ENVIRONMENT_VARIABLE = MinosCliRunner.HOME_ENVIRONMENT_VARIABLE;
    public static final String HOME_SYSTEM_PROPERTY = MinosCliRunner.HOME_SYSTEM_PROPERTY;

    /** Ends the line of a storage that does not open: {@code doctor} renders its report without the storage. */
    private static final String DOCTOR_REFERRAL = "; run `minos doctor`";

    private MinosLauncher() {
    }

    /** Opens the application of a MINOS_HOME; in production {@link MinosApplication#open}. */
    @FunctionalInterface
    interface ApplicationOpener {
        MinosApplication open(Path home) throws IOException;
    }

    /**
     * Runs a command line on an application opened on demand; in production {@link #run}. The command parses
     * its arguments before it needs the application: a usage error, a help request or a stateless command never
     * opens {@code MINOS_HOME}.
     */
    @FunctionalInterface
    interface CommandRunner {
        int run(LazyApplication application, String[] arguments, Appendable output, Appendable error)
                throws IOException;
    }

    public static void main(String[] arguments) {
        System.exit(launch(arguments, System.getenv(), System.getProperties(), System.out, System.err,
                MinosApplication::open, MinosLauncher::run));
    }

    /**
     * The process, without {@code System.exit}: returns the exit code. The application that a command opens
     * belongs to this launcher, which closes it on every exit path (success, error code, exception); a command
     * that does not need one opens none.
     */
    static int launch(
            String[] arguments,
            Map<String, String> environment,
            Properties properties,
            PrintStream out,
            PrintStream err,
            ApplicationOpener opener,
            CommandRunner runner
    ) {
        int exitCode;
        try {
            if (arguments.length == 1 && "--version".equals(arguments[0])) {
                out.println("MINOS " + VERSION);
                exitCode = CliExitCodes.SUCCESS;
            } else if (isHelp(arguments)) {
                out.println(MinosCli.usage());
                exitCode = CliExitCodes.SUCCESS;
            } else if (MinosCliRunner.isStatelessHelpRequest(arguments)) {
                exitCode = MinosCliRunner.runStatelessHelp(arguments, out, err);
            } else if (MinosCliRunner.isIdeHandshake(arguments)) {
                exitCode = MinosCliRunner.runIdeHandshake(arguments, out, err);
            } else {
                Path home = resolveHome(environment, properties);
                CliCommandSupport.useInternalFailureReporter(
                        new InternalFailureReporter("cli", home, environment, properties));
                exitCode = runOnHome(home, arguments, out, err, opener, runner);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            exitCode = CliExitCodes.EXECUTION_ERROR;
        } catch (LazyApplication.OpenFailure openFailure) {
            err.println("error: MINOS bootstrap failed: " + failureMessage(openFailure.failure()) + DOCTOR_REFERRAL);
            printReference(err, CliCommandSupport.traceExecutionFailure("launch", openFailure.failure()));
            exitCode = CliExitCodes.EXECUTION_ERROR;
        } catch (Exception exception) {
            // A route that opens the storage itself (explorer, mcp) fails here with the classified cause.
            String referral = exception instanceof StorageOpenFailure ? DOCTOR_REFERRAL : "";
            err.println("error: MINOS bootstrap failed: " + failureMessage(exception) + referral);
            printReference(err, CliCommandSupport.traceExecutionFailure("launch", exception));
            exitCode = CliExitCodes.EXECUTION_ERROR;
        } finally {
            CliCommandSupport.clearInternalFailureReporter();
        }
        return exitCode;
    }

    private static void printReference(PrintStream err, String referenceLine) {
        if (referenceLine != null) err.println(referenceLine);
    }

    /** A command that needs MINOS_HOME: the MCP route, the internal WSL worker, or a command on the application. */
    private static int runOnHome(Path home, String[] arguments, PrintStream out, PrintStream err,
                                 ApplicationOpener opener, CommandRunner runner) throws Exception {
        if (arguments.length == 1 && "mcp".equals(arguments[0])) {
            // Route before opening MinosApplication so Docker MCP does not touch native
            // business stores. The registered entry point (minos-app's McpBackendRouter)
            // still validates/hardens MINOS_HOME before it reads backend.properties or
            // performs any Docker side effect. ADR 0044: minos-cli cannot depend on
            // minos-mcp, so the route is an SPI resolved in MINOS's own class loader.
            return McpLaunchRoutes.resolve().run(home);
        }
        if (ExplorerCommandLine.matches(arguments)) {
            // Same rule as mcp: the surface is reached through the entry point the assembly registers, and the
            // launcher opens no application for it.
            return ExplorerCommandLine.run(arguments, home, err);
        }
        if (WslWorkerLaunch.isWorkerCommand(arguments)) {
            // The internal worker of the WSL2 route runs one provider: it opens no application, and the
            // composition root offers it on Linux only.
            return WslWorkerLaunch.run(arguments, WslIndexingWorker::forHome, home, out, err);
        }
        try (LazyApplication application = LazyApplication.opening(home, () -> opener.open(home))) {
            return runner.run(application, arguments, out, err);
        }
    }

    public static int run(
            Path home,
            String[] arguments,
            Appendable output,
            Appendable error
    ) throws IOException {
        return MinosCliRunner.run(home, arguments, output, error);
    }

    public static int run(
            MinosApplication application,
            String[] arguments,
            Appendable output,
            Appendable error
    ) throws IOException {
        return MinosCliRunner.run(application, arguments, output, error);
    }

    static int run(
            LazyApplication application,
            String[] arguments,
            Appendable output,
            Appendable error
    ) throws IOException {
        return MinosCliRunner.run(application, arguments, output, error);
    }

    static Path resolveHome(Map<String, String> environment, Properties properties) {
        return MinosCliRunner.resolveHome(environment, properties);
    }

    static String failureMessage(Exception exception) {
        return TerminalText.value(
                PublicErrorMessages.sanitize(exception.getMessage(), exception.getClass().getSimpleName()));
    }

    private static boolean isHelp(String[] arguments) {
        return arguments.length == 1 && CliCommandSupport.isHelp(arguments[0]);
    }
}
