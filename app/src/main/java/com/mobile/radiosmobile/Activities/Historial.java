package com.mobile.radiosmobile.Activities;

import static android.content.ContentValues.TAG;
import static android.graphics.Color.rgb;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.Html;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import com.mobile.radiosmobile.Adapter.HistorialAdapter;
import com.mobile.radiosmobile.Adapter.HistorialAdapterList;
import com.mobile.radiosmobile.Services.PlaybackHelper;
import androidx.media3.common.util.UnstableApi;
import com.mobile.radiosmobile.R;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

@UnstableApi
public class Historial extends AppCompatActivity {
    private ArrayList<HistorialAdapter> courseModalArrayList = new ArrayList<HistorialAdapter>();
    ListView listView;
    private HistorialAdapterList adapter;
    ArrayList<HashMap<String,String>> arrayList;
    TextView textView;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_preferits);

        listView = findViewById(R.id.list_favorite);
        textView = findViewById(R.id.textView);
        textView.setText(Html.fromHtml("<strong>Encara no has escoltat cap podcasts.</strong><br> Després torna aquí"));
        actualitzar();
        if (courseModalArrayList.size() == 0){
            textView.setVisibility(View.VISIBLE);
        }
        Log.i("favorit", courseModalArrayList.toString()+"   "+courseModalArrayList.size());

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                // Calculem la posició real a la llista original
                int realPosition = courseModalArrayList.size() - 1 - position;

                HistorialAdapter item = courseModalArrayList.get(realPosition);
                PlaybackHelper.play(Historial.this, item.getUrl(), item.getName(), item.getImatge(), "podcast", null, item.getNow(), true);
                overridePendingTransition(R.anim.right_in, R.anim.right_out);
            }
        });
        getSupportActionBar().setTitle("Historial");
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    }
    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return false;
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        overridePendingTransition(R.anim.one, R.anim.two);
    }

    boolean destruit = false;
    @Override
    public void onDestroy()

    {
        destruit = true;
        super.onDestroy();

    }
    private void actualitzar() {
        loadData();
        saveMarqueeState();

        // Creem una còpia per enviar a l'adapter
        ArrayList<HistorialAdapter> llistaInvertida = new ArrayList<>(courseModalArrayList);
        Collections.reverse(llistaInvertida);

        if (adapter == null) {
            adapter = new HistorialAdapterList(Historial.this, llistaInvertida);
            listView.setAdapter(adapter);
            registerForContextMenu(listView);
        } else {
            int firstVisiblePosition = listView.getFirstVisiblePosition();
            View firstVisibleView = listView.getChildAt(0);
            int top = (firstVisibleView == null) ? 0 : firstVisibleView.getTop();

            adapter.actualizarDatos(llistaInvertida);
            adapter.notifyDataSetChanged();

            restoreMarqueeState();
            listView.setSelectionFromTop(firstVisiblePosition, top);
        }

        new CountDownTimer(1000, 1000) {
            @Override
            public void onTick(long l) {}

            @Override
            public void onFinish() {
                if (!destruit) {
                    actualitzar();
                }
            }
        }.start();
    }

    private void saveMarqueeState() {
        for (int i = 0; i < listView.getChildCount(); i++) {
            View view = listView.getChildAt(i);
            if (view != null) {
                TextView marqueeTextView = view.findViewById(R.id.name); // Reemplaza R.id.name con tu ID de TextView
                if (marqueeTextView != null && marqueeTextView.isSelected()) {
                    marqueeTextView.setSelected(false);
                }
            }
        }
    }

    // Método para restaurar el estado del efecto marquee
    private void restoreMarqueeState() {
        for (int i = 0; i < listView.getChildCount(); i++) {
            View view = listView.getChildAt(i);
            if (view != null) {
                TextView marqueeTextView = view.findViewById(R.id.name); // Reemplaza R.id.name con tu ID de TextView
                if (marqueeTextView != null && !marqueeTextView.isSelected()) {
                    marqueeTextView.setSelected(true);
                }
            }
        }
    }
    private void loadData() {
        // method to load arraylist from shared prefs
        // initializing our shared prefs with name as
        // shared preferences.
        SharedPreferences sharedPreferences = getSharedPreferences("Historial", MODE_PRIVATE);

        // creating a variable for gson.
        Gson gson = new Gson();

        // below line is to get to string present from our
        // shared prefs if not present setting it as null.
        String json = sharedPreferences.getString("courses", null);

        Log.i("json", String.valueOf(json));

        // below line is to get the type of our array list.
        Type type = new TypeToken<ArrayList<HistorialAdapter>>() {}.getType();

        // in below line we are getting data from gson
        // and saving it to our array list
        courseModalArrayList = gson.fromJson(json, type);

        // checking below if the array list is empty or not
        if (courseModalArrayList == null) {
            // if the array list is empty
            // creating a new array list.
            courseModalArrayList = new ArrayList<>();
        }
    }
    private void saveData() {
        // method for saving the data in array list.
        // creating a variable for storing data in
        // shared preferences.
        SharedPreferences sharedPreferences = getSharedPreferences("Historial", MODE_PRIVATE);

        // creating a variable for editor to
        // store data in shared preferences.
        SharedPreferences.Editor editor = sharedPreferences.edit();

        // creating a new variable for gson.
        Gson gson = new Gson();

        // getting data from gson and storing it in a string.
        String json = gson.toJson(courseModalArrayList);

        // below line is to save data in shared
        // prefs in the form of string.
        editor.putString("courses", json);

        // below line is to apply changes
        // and save data in shared prefs.
        editor.apply();

        // after saving data we are displaying a toast message.
        Toast.makeText(Historial.this, "Borrat correctament!", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;

        // Convertim la posició visual a la posició real de la llista
        int realPosition = courseModalArrayList.size() - 1 - info.position;

        SpannableString s = new SpannableString(courseModalArrayList.get(realPosition).getName());
        s.setSpan(new ForegroundColorSpan(rgb(149, 218, 255)), 0, s.length(), 0);
        menu.setHeaderTitle(s);

        menu.add(Menu.NONE, R.id.list_favorite, Menu.NONE, "Esborrar");
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.list_favorite:
                AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();

                // Convertim la posició visual a la posició real
                int realPosition = courseModalArrayList.size() - 1 - info.position;

                Log.d(TAG, "removing item pos=" + realPosition);
                courseModalArrayList.remove(realPosition);
                saveData();
                return true;
            default:
                return super.onContextItemSelected(item);
        }
    }
}