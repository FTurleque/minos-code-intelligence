package com.minos.cli.operations;

import com.minos.application.ResumableRunInventory;

import java.io.IOException;

/** Gives {@code minos doctor} the runs offered for resume across the registry (ADR 0039 sec. 6). */
@FunctionalInterface
public interface ResumableRunsSource {

    ResumableRunInventory resumableRuns() throws IOException;
}
