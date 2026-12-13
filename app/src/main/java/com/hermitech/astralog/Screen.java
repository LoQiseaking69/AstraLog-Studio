package com.hermitech.astralog;

import android.content.Context;
import android.view.View;

/** One page of the app. Tabs are root screens; editors and the recorder are pushed on top. */
public abstract class Screen {
    protected final MainActivity host;
    protected final Context c;
    private View view;

    protected Screen(MainActivity host) {
        this.host = host;
        this.c = host;
    }

    protected abstract View build();

    public abstract String title();

    public String subtitle() {
        return "";
    }

    public final View view() {
        if (view == null) view = build();
        return view;
    }

    /** Throws the built view away so the next show builds it fresh. */
    protected final void rebuild() {
        view = null;
        host.refresh(this);
    }

    public void onShow() {}

    public void onHide() {}

    public void onDestroy() {}

    /** True when the screen handled back itself. */
    public boolean onBack() {
        return false;
    }
}
