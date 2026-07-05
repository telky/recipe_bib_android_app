package com.rezeptbibliothek.app.import_engine;

import com.rezeptbibliothek.app.domain.RecognitionEngine;

/**
 * Java helper that creates ImportEngineImpl with null Context for JVM unit testing.
 * This bypasses Kotlin's compile-time null-safety check on the Context parameter.
 *
 * Safe to use for testing importFromText which does not access Context.
 */
public final class ImportEngineTestHelper {

    private ImportEngineTestHelper() {
        // utility class
    }

    /**
     * Creates an ImportEngineImpl suitable for testing importFromText.
     * Context is null — calling importFromClipboard or importFromShareIntent will NPE.
     */
    public static ImportEngineImpl createForTesting(RecognitionEngine recognitionEngine) {
        return new ImportEngineImpl(recognitionEngine, null);
    }
}
