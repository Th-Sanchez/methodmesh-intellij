package com.methodmesh.intellij;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@State(
        name = "MethodMeshSettings",
        storages = @Storage("MethodMeshSettings.xml")
)
public final class MethodMeshSettings implements PersistentStateComponent<MethodMeshSettings.State> {

    public static final class State {
        public String standaloneJarPath = "";
    }

    private State state = new State();

    public static MethodMeshSettings getInstance() {
        return ApplicationManager.getApplication().getService(MethodMeshSettings.class);
    }

    @Override
    public @NotNull State getState() {
        return state;
    }

    @Override
    public void loadState(@NotNull State state) {
        this.state = state;
    }

    public String getStandaloneJarPath() {
        return state.standaloneJarPath == null ? "" : state.standaloneJarPath.trim();
    }

    public void setStandaloneJarPath(@Nullable String path) {
        this.state.standaloneJarPath = path == null ? "" : path.trim();
    }
}
