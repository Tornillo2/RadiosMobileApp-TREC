package com.mobile.radiosmobile.Adapter;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.bumptech.glide.Glide;

import com.mobile.radiosmobile.R;

import java.util.List;

public class HistorialAdapterList extends BaseAdapter {

    private List<HistorialAdapter> spacecrafts;
    private Context context;

    public HistorialAdapterList(Context context, List<HistorialAdapter> spacecrafts) {
        this.context = context;
        this.spacecrafts = spacecrafts;
    }

    public void actualizarDatos(List<HistorialAdapter> nuevosDatos) {
        // Actualizar los datos del adaptador con los nuevos datos recibidos
        this.spacecrafts = nuevosDatos;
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
            view = LayoutInflater.from(context).inflate(R.layout.model_historial, viewGroup, false);
        }
        HistorialAdapter thisSpacecraft = spacecrafts.get(position);
        ImageView imatge = view.findViewById(R.id.image_favorit);
        ProgressBar progressBar = view.findViewById(R.id.position);

        android.util.Log.i("position", position + "");

        Glide.with(context).load(thisSpacecraft.getImatge()).placeholder(R.drawable.tune).error(R.drawable.tune).into(imatge);
        TextView nom_radio = view.findViewById(R.id.name);
        if (thisSpacecraft.getImatge()== null) {
            nom_radio.setText(thisSpacecraft.getName()+ "    DESCARREGAT");
        } else {
            nom_radio.setText(thisSpacecraft.getName());
        }

        nom_radio.setSelected(true);

        progressBar.setMax(Math.toIntExact(thisSpacecraft.getTot()));
        progressBar.setProgress(Math.toIntExact(thisSpacecraft.getNow()));

        int dur = Math.toIntExact(thisSpacecraft.getNow());
        int hrs = (dur / 3600000);
        int mns = (dur / 60000) % 60000;
        int scs = dur % 60000 / 1000;
        if (hrs == 1) {
            mns = mns - 60;
        }
        if (hrs == 2) {
            mns = mns - 120;
        }
        if (hrs == 3) {
            mns = mns - 180;
        }
        if (hrs == 4) {
            mns = mns - 240;
        }
        if (hrs == 5) {
            mns = mns - 300;
        }
        if (hrs == 6) {
            mns = mns - 360;
        }
        if (hrs == 7) {
            mns = mns - 420;
        }
        if (hrs == 8) {
            mns = mns - 480;
        }
        if (hrs == 9) {
            mns = mns - 540;
        }
        if (hrs == 10) {
            mns = mns - 600;
        }
        TextView ara = view.findViewById(R.id.ara_text);
        String tiempo;
        if (hrs == 0){
            tiempo = String.format("%02d:%02d", mns, scs);
            ara.setText(tiempo);
        } else {
            tiempo = String.format("%02d:%02d:%02d", hrs, mns, scs);
            ara.setText(tiempo);
        }




        int dur1 = Math.toIntExact(thisSpacecraft.getTot());
        int hrs1 = (dur1 / 3600000);
        int mns1 = (dur1 / 60000) % 60000;
        int scs1 = dur1 % 60000 / 1000;
        if (hrs1 == 1) {
            mns1 = mns1 - 60;
        }
        if (hrs1 == 2) {
            mns1 = mns1 - 120;
        }
        if (hrs1 == 3) {
            mns1 = mns1 - 180;
        }
        if (hrs1 == 4) {
            mns1 = mns1 - 240;
        }
        if (hrs1 == 5) {
            mns1 = mns1 - 300;
        }
        if (hrs1 == 6) {
            mns1 = mns1 - 360;
        }
        if (hrs1 == 7) {
            mns1 = mns1 - 420;
        }
        if (hrs1 == 8) {
            mns1 = mns1 - 480;
        }
        if (hrs1 == 9) {
            mns1 = mns1 - 540;
        }
        if (hrs1 == 10) {
            mns1 = mns1 - 600;
        }
        TextView tot = view.findViewById(R.id.tot_text);
        String tiempo2;
        if (hrs1 == 0){
            tiempo2 = String.format("%02d:%02d", mns1, scs1);
            tot.setText(tiempo2);
        } else {
            tiempo2 = String.format("%02d:%02d:%02d", hrs1, mns1, scs1);
            tot.setText(tiempo2);
        }



        return view;
    }
}
