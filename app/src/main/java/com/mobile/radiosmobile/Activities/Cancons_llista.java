package com.mobile.radiosmobile.Activities;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.drawable.DrawableCompat;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.AsyncTask;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.RelativeLayout;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.CollapsingToolbarLayout;
import com.google.common.reflect.TypeToken;
import com.google.gson.Gson;
import com.mobile.radiosmobile.Adapter.Cançons;
import com.mobile.radiosmobile.Adapter.CançonsAdapter;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Services.PlaybackHelper;
import androidx.media3.common.util.UnstableApi;
import com.squareup.picasso.Picasso;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.util.ArrayList;

@UnstableApi
public class Cancons_llista extends AppCompatActivity {
    ArrayList<Cançons> cançons = new ArrayList<>();

    private boolean isToolbarVisible = false;
    @SuppressLint("ResourceAsColor")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cancons_llista);



        Intent intent = getIntent();
        Gson gson = new Gson();
        String songsListJson = intent.getStringExtra("cancons");
        if (songsListJson != null) {
            Type type = new TypeToken<ArrayList<Cançons>>() {}.getType();
            cançons = gson.fromJson(songsListJson, type);

        }
        AppBarLayout appBarLayout = findViewById(R.id.app_bar_layout);
        CollapsingToolbarLayout collapsingToolbarLayout = findViewById(R.id.collapsing_toolbar_layout);
        Toolbar toolbar = findViewById(R.id.toolbar);

        setSupportActionBar(toolbar);

        collapsingToolbarLayout.setTitle(intent.getStringExtra("nom"));
        collapsingToolbarLayout.setExpandedTitleColor(Color.WHITE);


        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        ImageView imageView = findViewById(R.id.imageView);

        Picasso.get().load(intent.getStringExtra("imatge")).into(imageView);

        ListView lista = findViewById(R.id.cançons);

        // Assegura't que el ListView estigui vinculat al camp ArrayList
        lista.setAdapter(new CançonsAdapter(this, cançons));

        int alturaTotal = 106*lista.getAdapter().getCount();

        // Establece la altura de la lista
        Resources r = getResources();
        float height = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, alturaTotal, r.getDisplayMetrics());
        DisplayMetrics displayMetrics = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
        int width = displayMetrics.widthPixels;
        lista.setLayoutParams(new RelativeLayout.LayoutParams((int) width, (int) height));
        // Crea un OnClickListener per al ListView
        lista.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                // Obté la llista seleccionada
                Cançons lista = cançons.get(position);
                // Envia la llista seleccionada a l'altra activity
                PlaybackHelper.play(Cancons_llista.this, lista.getUrl(), lista.getNom(), lista.getImatge(), "podcast", null, 0, true);
                overridePendingTransition(R.anim.right_in, R.anim.right_out);




            }
        });
        new GetImageFromUrl().execute(intent.getStringExtra("imatge"));

    }
    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return false;
    }
    @Override
    public void onBackPressed() {
        super.onBackPressed();
        overridePendingTransition(R.anim.left_in, R.anim.left_out);

    }
    Bitmap bitmap;
    public class GetImageFromUrl extends AsyncTask<String, Void, Bitmap> {
        public GetImageFromUrl(){

        }
        @Override
        protected Bitmap doInBackground(String... url) {
            String stringUrl = url[0];
            bitmap = null;
            InputStream inputStream;
            try {
                inputStream = new java.net.URL(stringUrl).openStream();
                bitmap = BitmapFactory.decodeStream(inputStream);
            } catch (IOException e) {
                e.printStackTrace();
            }
            return bitmap;
        }
        @Override
        protected void onPostExecute(Bitmap bm){
            super.onPostExecute(bitmap);
            int domination_color = getDominantColor(bm);

            CollapsingToolbarLayout layout = findViewById(R.id.collapsing_toolbar_layout);
            //String hex = String.format("#%02x%02x%02x%02x", alpha,red, green, blue);

            String color1 = Integer.toHexString(domination_color);
            int endColor = Color.parseColor("#000000");



            // Crear un Drawable con el degradado
            GradientDrawable gd = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[] {(int)Long.parseLong(color1, 16),endColor});
            gd.setCornerRadius(0f);


            layout.setBackgroundDrawable(gd);


            Drawable unwrappedDrawable2 = AppCompatResources.getDrawable(Cancons_llista.this, R.drawable.color_toolbar);
            Drawable wrappedDrawable2 = DrawableCompat.wrap(unwrappedDrawable2);
            DrawableCompat.setTint(wrappedDrawable2, domination_color);











            //getSupportActionBar().setBackgroundDrawable(wrappedDrawable2);


        }
    }
    public static int getDominantColor(Bitmap bitmap) {
        if (null == bitmap) return Color.TRANSPARENT;

        int redBucket    = 0;
        int greenBucket  = 0;
        int blueBucket   = 0;
        int alphaBucket  = 0;

        boolean hasAlpha = bitmap.hasAlpha();
        int pixelCount   = bitmap.getWidth() * bitmap.getHeight();
        int[] pixels     = new int[pixelCount];

        bitmap.getPixels(
                pixels,
                0,
                bitmap.getWidth(),
                0,
                0,
                bitmap.getWidth(),
                bitmap.getHeight()
        );

        for (int y = 0, h = bitmap.getHeight(); y < h; y++){
            for (int x = 0, w = bitmap.getWidth(); x < w; x++){
                int color   =  pixels[x + y * w];            // x + y * width
                redBucket   += (color >> 16) & 0xFF;         // Color.red
                greenBucket += (color >> 8) & 0xFF;          // Color.greed
                blueBucket  += (color & 0xFF);               // Color.blue
                if (hasAlpha) alphaBucket += (color >>> 24); // Color.alpha
            }
        }

        return Color.argb(
                (hasAlpha) ? (alphaBucket / pixelCount) : 255,
                redBucket / pixelCount,
                greenBucket / pixelCount,
                blueBucket / pixelCount
        );
    }
}
