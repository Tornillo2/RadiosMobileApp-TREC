package com.mobile.radiosmobile.Activities;

import static android.content.ContentValues.TAG;
import static android.graphics.Color.rgb;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Html;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListAdapter;
import android.widget.ListView;
import android.widget.SimpleAdapter;
import android.widget.TextView;
import android.widget.Toast;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mobile.radiosmobile.Adapter.FavoriteAdapterList;
import com.mobile.radiosmobile.Adapter.FavoritsAdapter;
import com.mobile.radiosmobile.Services.PlaybackHelper;
import androidx.media3.common.util.UnstableApi;
import com.mobile.radiosmobile.R;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@UnstableApi
public class Preferits extends AppCompatActivity {
    private ArrayList<FavoritsAdapter> courseModalArrayList = new ArrayList<FavoritsAdapter>();
    ListView listView;
    private FavoriteAdapterList adapter;
    ArrayList<HashMap<String,String>> arrayList;
    TextView textView;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_preferits);

        listView = findViewById(R.id.list_favorite);
        textView = findViewById(R.id.textView);
        textView.setText(Html.fromHtml("<strong>Encara no has triat cap preferit.</strong><br> Després torna aquí"));
        loadData();
        populateListView(courseModalArrayList);
        if (courseModalArrayList.size() == 0){
            textView.setVisibility(View.VISIBLE);
        }
        Log.i("favorit", courseModalArrayList.toString()+"   "+courseModalArrayList.size());

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                PlaybackHelper.play(Preferits.this, courseModalArrayList.get(position).getUrl(), courseModalArrayList.get(position).getName(), courseModalArrayList.get(position).getImatge(), "podcast", null, 0, true);
                Preferits.this.overridePendingTransition(R.anim.right_in, R.anim.right_out);

            }
        });
        getSupportActionBar().setTitle("Preferits");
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
    private void populateListView(List<FavoritsAdapter> spacecraftList) {

        adapter = new FavoriteAdapterList(Preferits.this, spacecraftList);
        listView.setAdapter(adapter);

                registerForContextMenu(listView);
    }
    private void buildRecyclerView() {
        arrayList=new ArrayList<>();

        for (int i = 0;i<courseModalArrayList.size();i++){
            Log.i(i+"",courseModalArrayList.get(i).getName());
            Log.i(i+"",courseModalArrayList.get(i).getUrl());
            Log.i(i+"",courseModalArrayList.get(i).getImatge());
            HashMap<String,String> data = new HashMap<>();
            data.put("name",courseModalArrayList.get(i).getName());


            arrayList.add(data);


        }
        ListAdapter adapter = new SimpleAdapter(Preferits.this,arrayList,R.layout.model_favorit
                ,new String[]{"name"},new int[]{R.id.name});
        listView.setAdapter(adapter);
        Log.i("arraylist",courseModalArrayList.toString());

    }
    private void loadData() {
        // method to load arraylist from shared prefs
        // initializing our shared prefs with name as
        // shared preferences.
        SharedPreferences sharedPreferences = Preferits.this.getSharedPreferences("Favorit", MODE_PRIVATE);

        // creating a variable for gson.
        Gson gson = new Gson();

        // below line is to get to string present from our
        // shared prefs if not present setting it as null.
        String json = sharedPreferences.getString("courses", null);

        // below line is to get the type of our array list.
        Type type = new TypeToken<ArrayList<FavoritsAdapter>>() {}.getType();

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
        SharedPreferences sharedPreferences = Preferits.this.getSharedPreferences("Favorit", MODE_PRIVATE);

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
        Toast.makeText(Preferits.this, "Borrat correctament!", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
        SpannableString s = new SpannableString(courseModalArrayList.get(info.position).getName());
        s.setSpan(new ForegroundColorSpan(rgb(149, 218, 255)), 0, s.length(), 0);
        menu.setHeaderTitle(s);

        menu.add(Menu.NONE, R.id.list_favorite, Menu.NONE, "Esborrar");
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.list_favorite:
                AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
                Log.d(TAG, "removing item pos=" + info.position);
                courseModalArrayList.remove(info.position);
                saveData();
                populateListView(courseModalArrayList);
                return true;
            default:
                return super.onContextItemSelected(item);
        }
    }
}