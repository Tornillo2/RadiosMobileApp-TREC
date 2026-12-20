package com.mobile.radiosmobile.Adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import com.mobile.radiosmobile.R;
import com.squareup.picasso.Picasso;

import java.util.ArrayList;

public class CançonsAdapter extends BaseAdapter {
    private Context context;
    private ArrayList<Cançons> cançons;

    public CançonsAdapter(Context context, ArrayList<Cançons> cançons) {
        this.context = context;
        this.cançons = cançons;
    }

    @Override
    public int getCount() {
        return cançons.size();
    }

    @Override
    public Object getItem(int position) {
        return cançons.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {

        // Crea la vista si no existeix
        if (convertView == null) {
            LayoutInflater inflater = (LayoutInflater) context.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
            convertView = inflater.inflate(R.layout.item_canco, null);
        }

        // Obté la llista de la posició
        Cançons lista = cançons.get(position);

        // Assigna el nom de la llista al textview
        TextView textViewNombre = convertView.findViewById(R.id.nom_llista);
        textViewNombre.setText(lista.getNom());

        ImageView imageView = convertView.findViewById(R.id.imatge_llista);

        Picasso.get().load(lista.getImatge()).into(imageView);

        // Retorna la vista
        return convertView;
    }
}
