package nl.pallett.jsoneditor.controller;

import nl.pallett.jsoneditor.FileOpenIntegration;
import nl.pallett.jsoneditor.actions.AbstractActionWithState;
import nl.pallett.jsoneditor.actions.ActionManager;
import nl.pallett.jsoneditor.actions.ActionManager.Action;
import nl.pallett.jsoneditor.model.EditorDocument;
import nl.pallett.jsoneditor.model.EditorDocument.Property;
import nl.pallett.jsoneditor.ui.MainFrame;
import nl.pallett.jsoneditor.view.MainView;
import nl.pallett.jsoneditor.view.editor.EditorPanelView;
import nl.pallett.jsoneditor.view.editor.EditorTabbedView;
import org.jspecify.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class EditorManager {

    private final MainView mainView;

    private final EditorTabbedView tabbedView;

    private final ActionManager actionManager;

    private final Map<EditorDocument, EditorPanelView> openDocuments = new HashMap<>();

    private static final int DEFAULT_FONT_SIZE = 13;
    private int currentFontSize = DEFAULT_FONT_SIZE;

    public EditorManager(MainView mainView, EditorTabbedView tabbedView) {
        this.tabbedView = tabbedView;
        this.mainView = mainView;
        tabbedView.setEditorManager(this);

        this.actionManager = new ActionManager(this);

        FileOpenIntegration.setFileOpenHandler(this::openFile);
        FileOpenIntegration.markReady();

        tabbedView.addChangeEditorPanelListener(actionManager::updateState);
        tabbedView.addCloseEditorPanelListener(this::closeDocument);
    }

    public void newDocument() {
        EditorDocument newDoc = new EditorDocument("Untitled", null);
        EditorPanelView editorPanelView = tabbedView.addTab(newDoc);

        addDocument(newDoc, editorPanelView);
    }

    public void selectFileToOpen() {
        File[] filesToOpen = mainView.showOpenFileDialog();
        for(File file : filesToOpen) {
            openFile(file.toPath());
        }
    }

    public void saveFile(EditorDocument editorDocument) {
        if (editorDocument == null) {
            // TODO: improve error handling
            MainFrame.showError(new IllegalStateException("Unable to save; no active document opened"));
            return;
        }

        if (editorDocument.getFilePath() == null) {
            saveFileAs(editorDocument);
            return;
        }

        try {
            Files.writeString(editorDocument.getFilePath(), editorDocument.getContents());
        } catch (IOException e) {
            // TODO: improve error handling
            MainFrame.showError(e);
            return;
        }

        editorDocument.resetDirtyMark();
    }

    public void saveFileAs() {
        saveFileAs(getActiveDocument());
    }

    private void saveFileAs(@Nullable EditorDocument editorDocument) {
        if (editorDocument == null) {
            return;
        }

        File saveToFile = mainView.showSaveFileDialog(editorDocument.getName());
        if (saveToFile == null) {
            return;
        }

        editorDocument.setFilePath(saveToFile.toPath());
        saveFile(editorDocument);
    }

    /**
     * Determines whether the given editor may be closed. When its document has unsaved changes, the user is asked
     * whether to save them first.
     *
     * @param editorPanelView the editor that is about to be closed
     * @return true if the editor can be closed, false if closing must be aborted
     */
    public boolean requestCloseDocument(EditorPanelView editorPanelView) {
        EditorDocument editorDocument = editorPanelView.getEditorDocument();
        if (!editorDocument.isDirty()) {
            return true;
        }

        tabbedView.showTab(editorPanelView);

        return switch (mainView.showUnsavedChangesDialog(editorDocument.getName())) {
            case SAVE -> {
                saveFile(editorDocument);
                // still dirty when the save dialog was cancelled or writing failed
                yield !editorDocument.isDirty();
            }
            case DISCARD -> true;
            default -> false;
        };
    }

    public void openFile(Path file) {
        Optional<EditorPanelView> alreadyOpenEditor = openDocuments.entrySet().stream()
            .filter(entry -> file.equals(entry.getKey().getFilePath()))
            .map(Map.Entry::getValue)
            .findFirst();

        if (alreadyOpenEditor.isPresent()) {
            tabbedView.showTab(alreadyOpenEditor.get());
            return;
        }

        EditorDocument document = new EditorDocument(file.getFileName().toString(), file);
        EditorPanelView editorPanelView = tabbedView.addTab(document);

        addDocument(document, editorPanelView);
    }

    public void openFile(File file) {
        openFile(file.toPath());
    }

    public ActionManager getActionManager() {
        return actionManager;
    }

    private void closeDocument(@Nullable EditorPanelView editorPanelView) {
        if (editorPanelView != null) {
            EditorDocument editorDocument = openDocuments.entrySet()
                .stream()
                .filter(entry -> Objects.equals(entry.getValue(), editorPanelView))
                .map(e -> e.getKey())
                .findFirst().orElse(null);

            if (editorDocument != null) {
                openDocuments.remove(editorDocument);
            }
        }
    }

    /**
     * Determines whether all open editors may be closed, asking the user about each document with unsaved changes.
     * Stops at the first editor for which closing is aborted.
     *
     * @return true if all editors can be closed, false if closing must be aborted
     */
    public boolean requestCloseAllDocuments() {
        for (EditorPanelView editorPanelView : tabbedView.getEditorPanels()) {
            if (!requestCloseDocument(editorPanelView)) {
                return false;
            }
        }
        return true;
    }

    public @Nullable EditorDocument getActiveDocument() {
        EditorPanelView activeEditorPanel = tabbedView.getActiveEditorPanel();
        if (activeEditorPanel != null) {
            return openDocuments.entrySet()
                .stream()
                .filter(entry -> Objects.equals(entry.getValue(), activeEditorPanel))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
        }
        return null;
    }

    public @Nullable EditorPanelView getActiveEditorPanel() {
        return tabbedView.getActiveEditorPanel();
    }

    public void increaseFontSize() {
        applyFontSize(++currentFontSize);
    }

    public void decreaseFontSize() {
        if (currentFontSize > 6) {
            applyFontSize(--currentFontSize);
        }
    }

    public void resetFontSize() {
        currentFontSize = DEFAULT_FONT_SIZE;
        applyFontSize(currentFontSize);
    }

    private void applyFontSize(int size) {
        openDocuments.values().forEach(ep -> ep.getCodePanel().setFontSize(size));
    }

    private void addDocument(EditorDocument document, EditorPanelView editorPanelView) {
        openDocuments.put(document, editorPanelView);
        editorPanelView.getCodePanel().setFontSize(currentFontSize);

        document.addPropertyChangeListener(evt -> {
            if (EditorDocument.Property.CONTENTS.name().equals(evt.getPropertyName())) {
                this.actionManager.updateState(editorPanelView);
            }

            if (Property.FILE_PATH.name().equals(evt.getPropertyName())) {
                ((AbstractActionWithState)this.actionManager.getAction(Action.SAVE)).updateState(editorPanelView);
            }
        });
    }

}
