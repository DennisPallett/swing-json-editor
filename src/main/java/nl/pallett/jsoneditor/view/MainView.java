package nl.pallett.jsoneditor.view;

import org.jspecify.annotations.Nullable;

import java.io.File;

public interface MainView {
    File[] showOpenFileDialog();
    @Nullable File showSaveFileDialog(String initialFilename);
    UnsavedChangesChoice showUnsavedChangesDialog(String documentName);

    enum UnsavedChangesChoice {
        SAVE,
        DISCARD,
        CANCEL
    }
}
