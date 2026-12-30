package com.minos.cli.command;

import com.minos.cli.support.CliCommandSupport;
import com.minos.cli.support.CliExitCodes;
import com.minos.cli.support.CliJson;
import com.minos.cli.support.CliOptions;
import com.minos.output.SymbolOutputFormat;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Versioned discovery handshake for external IDE clients. */
public final class IdeCommand {

    public static final String NAME = "ide";
    public static final String PROTOCOL_ID = "minos-ide";
    public static final String PROTOCOL_VERSION = "1";

    private static final List<String> CAPABILITIES = List.of(
            "project-status",
            "symbol-navigation",
            "architecture",
            "impact",
            "related-tests",
            "index-lifecycle",
            "doctor",
            "git-activity",
            "program-graph",
            "impact-v2",
            "security-paths",
            "semantic-index-status",
            "semantic-index-sync",
            "semantic-search",
            "hybrid-search",
            "hybrid-context",
            "document-search"
    );

    private static final String USAGE = """
            Usage: minos ide handshake [--format <text|json>]
            """.stripTrailing();

    private static final CliOptions.Spec HANDSHAKE_OPTIONS = CliOptions.spec().text("--format");

    public int run(String[] arguments, Appendable output, Appendable error) throws IOException {
        if (arguments.length == 1 && CliCommandSupport.isHelp(arguments[0])) {
            output.append(USAGE).append('\n');
            return CliExitCodes.SUCCESS;
        }
        if (arguments.length == 0 || !"handshake".equals(arguments[0])) {
            error.append("error: expected `ide handshake`\n").append(USAGE).append('\n');
            return CliExitCodes.USAGE_ERROR;
        }

        SymbolOutputFormat format;
        try {
            format = parseFormat(arguments);
        } catch (IllegalArgumentException exception) {
            error.append("error: ").append(exception.getMessage()).append('\n').append(USAGE).append('\n');
            return CliExitCodes.USAGE_ERROR;
        }

        if (format == SymbolOutputFormat.JSON) {
            Map<String, Object> handshake = new LinkedHashMap<>();
            handshake.put("protocol", PROTOCOL_ID);
            handshake.put("protocolVersion", PROTOCOL_VERSION);
            handshake.put("minCompatibleVersion", PROTOCOL_VERSION);
            handshake.put("maxCompatibleVersion", PROTOCOL_VERSION);
            handshake.put("transport", "cli-json-process");
            handshake.put("capabilities", CAPABILITIES);
            output.append(CliJson.render(handshake)).append('\n');
        } else {
            output.append("protocol: ").append(PROTOCOL_ID).append('\n')
                    .append("protocolVersion: ").append(PROTOCOL_VERSION).append('\n')
                    .append("transport: cli-json-process\n")
                    .append("capabilities: ").append(String.join(",", CAPABILITIES)).append('\n');
        }
        return CliExitCodes.SUCCESS;
    }

    public static String usage() {
        return USAGE;
    }

    /** The handshake answers JSON unless {@code --format text} is given. */
    private static SymbolOutputFormat parseFormat(String[] arguments) {
        String format = HANDSHAKE_OPTIONS.parse(arguments, 1).text("--format");
        return format == null ? SymbolOutputFormat.JSON : SymbolOutputFormat.parse(format);
    }
}
