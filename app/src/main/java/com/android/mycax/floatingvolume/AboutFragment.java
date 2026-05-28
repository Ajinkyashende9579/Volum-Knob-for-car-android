package com.android.mycax.floatingvolume;

import android.content.Context;
import android.os.Bundle;
import android.view.View;

import com.marcoscg.easyabout.EasyAboutFragment;
import com.marcoscg.easyabout.items.AboutCard;
import com.marcoscg.easyabout.items.NormalAboutItem;

public class AboutFragment extends EasyAboutFragment {

    @Override
    protected void configureFragment(final Context context, View rootView, Bundle savedInstanceState) {
        addCard(new AboutCard.Builder(context)
                .addItem(new NormalAboutItem.Builder(context)
                        .setTitle(R.string.app_name)
                        .setSubtitle(R.string.app_author)
                        .build())
                .addItem(new NormalAboutItem.Builder(context)
                        .setTitle(R.string.app_version_label)
                        .build())
                .build());
    }
}
