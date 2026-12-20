package com.mobile.radiosmobile.Adapter;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.bumptech.glide.Glide;

import com.mobile.radiosmobile.R;

import java.util.List;

public class FavoriteAdapterList extends BaseAdapter {

    private List<FavoritsAdapter> spacecrafts;
    private Context context;

    public FavoriteAdapterList(Context context, List<FavoritsAdapter> spacecrafts) {
        this.context = context;
        this.spacecrafts = spacecrafts;
    }

    @Override
    public int getCount() {
        return spacecrafts.size();
    }

    @Override
    public Object getItem(int pos) {
        return spacecrafts.get(pos);
    }

    @Override
    public long getItemId(int pos) {
        return pos;
    }

    @SuppressLint("SetTextI18n")
    @Override
    public View getView(int position, View view, ViewGroup viewGroup) {
        if (view == null) {
            //view=LayoutInflater.from(context).inflate(R.layout.model,viewGroup,false);
            view = LayoutInflater.from(context).inflate(R.layout.model_favorit, viewGroup, false);
        }
        FavoritsAdapter thisSpacecraft = spacecrafts.get(position);
        ImageView imatge = view.findViewById(R.id.image_favorit);

        android.util.Log.i("position", position + "");

        Glide.with(context).load(thisSpacecraft.getImatge()).placeholder(R.drawable.tune).error(R.drawable.tune).into(imatge);
        TextView nom_radio = view.findViewById(R.id.name);
        nom_radio.setText(thisSpacecraft.getName());
        nom_radio.setSelected(true);




        return view;
    }
}
