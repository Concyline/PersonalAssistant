package com.personalassistant.app.ui;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.personalassistant.app.data.AgentConfig;
import com.personalassistant.app.data.AndroidChannelRepository;
import com.personalassistant.app.viewmodel.AssistantViewModel;

public final class AssistantViewModelFactory implements ViewModelProvider.Factory {

    private final Context appContext;

    public AssistantViewModelFactory(Context context) {
        this.appContext = context.getApplicationContext();
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        AndroidChannelRepository repository =
                new AndroidChannelRepository(appContext, AgentConfig.fromBuildConfig());
        return (T) new AssistantViewModel(repository);
    }
}
