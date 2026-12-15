package com.example.myapplication.portfolio;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PortfolioActivity extends Activity {
    private static final int PICK_PDF = 13;
    private static final long LIMIT = 50L * 1024 * 1024;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private ImageView image;
    private TextView status;
    private Button previous, next;
    private PdfRenderer renderer;
    private File cached;
    private boolean destroyed;
    private int request, shown, count;
    private boolean busy;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(246, 248, 252));
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20),dp(20),dp(20),dp(20));
        scroll.addView(content);
        setContentView(scroll);
        TextView heading = new TextView(this);
        heading.setText("Pocket PDF Reader"); heading.setTextColor(Color.rgb(19,33,58));
        heading.setTextSize(27); heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(heading);
        Button open = button("Choose a PDF");
        open.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("application/pdf");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(intent, PICK_PDF); }
            catch (ActivityNotFoundException ignored) { status.setText("No document picker is available."); }
        });
        content.addView(open);
        Button demo = button("Open sample PDF");
        demo.setOnClickListener(v -> open(null));
        content.addView(demo);
        LinearLayout controls = new LinearLayout(this);
        previous = button("Previous page"); next = button("Next page");
        controls.addView(previous,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        controls.addView(next,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        content.addView(controls);
        previous.setOnClickListener(v -> navigate(shown-1));
        next.setOnClickListener(v -> navigate(shown+1));
        status = new TextView(this);
        status.setText("Open a PDF to get started. This reader does not upload documents.");
        status.setTextSize(16); status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(status);
        image = new ImageView(this);
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setContentDescription("PDF page preview");
        content.addView(image,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
        syncButtons();
    }
    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private Button button(String text) {
        Button button = new Button(this); button.setText(text); button.setAllCaps(false); return button;
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if(code==PICK_PDF && result==RESULT_OK && data!=null && data.getData()!=null) open(data.getData());
    }
    private void open(Uri uri) {
        final int token = ++request;
        image.setImageDrawable(null);
        count=0; shown=0; busy=true; syncButtons(); status.setText("Opening PDF…");
        worker.execute(() -> {
            closeDocument();
            try {
                cached=File.createTempFile("portfolio-doc-", ".pdf", getCacheDir());
                try (InputStream input=uri==null ? getAssets().open("sample.pdf") : getContentResolver().openInputStream(uri);
                     FileOutputStream output=new FileOutputStream(cached)) {
                    if(input==null) throw new IOException("Missing PDF stream");
                    byte[] data=new byte[32768]; int length; long total=0;
                    while ((length=input.read(data))!=-1) {
                        total+=length;
                        if(total>LIMIT) throw new IOException("PDF too large");
                        output.write(data,0,length);
                    }
                }
                ParcelFileDescriptor fd=ParcelFileDescriptor.open(cached, ParcelFileDescriptor.MODE_READ_ONLY);
                try { renderer=new PdfRenderer(fd); }
                catch (Exception e) { fd.close(); throw e; }
                render(token,0);
            } catch (Exception e) {
                closeDocument();
                failed(token,"Couldn’t open this PDF. Try an unprotected PDF under 50 MB.");
            }
        });
    }
    private void navigate(int page) {
        if(busy || page<0 || page>=count) return;
        busy=true; syncButtons(); final int token=request;
        worker.execute(() -> {
            try { render(token,page); }
            catch(Exception e) { failed(token,"Couldn’t render that page."); }
        });
    }
    private void render(int token,int index) {
        int pages=renderer.getPageCount();
        Bitmap bitmap;
        try(PdfRenderer.Page page=renderer.openPage(index)) {
            double scale=Math.min(2.0,1600.0/Math.max(page.getWidth(),page.getHeight()));
            int width=Math.max(1,(int)Math.round(page.getWidth()*scale));
            int height=Math.max(1,(int)Math.round(page.getHeight()*scale));
            bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(Color.WHITE);
            page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
        }
        runOnUiThread(() -> {
            if(destroyed || token!=request) { bitmap.recycle(); return; }
            shown=index; count=pages; busy=false;
            image.setImageBitmap(bitmap);
            status.setText("Page "+(index+1)+" of "+pages);
            image.setContentDescription("PDF page "+(index+1)+" of "+pages);
            syncButtons();
        });
    }
    private void failed(int token,String message) {
        runOnUiThread(() -> {
            if(destroyed || token!=request) return;
            busy=false; status.setText(message); syncButtons();
        });
    }
    private void syncButtons() {
        previous.setEnabled(!busy && count>0 && shown>0);
        next.setEnabled(!busy && count>0 && shown+1<count);
    }
    private void closeDocument() {
        if(renderer!=null) { renderer.close(); renderer=null; }
        if(cached!=null) { cached.delete(); cached=null; }
    }
    @Override protected void onDestroy() {
        destroyed=true; ++request;
        worker.execute(this::closeDocument);
        worker.shutdown();
        super.onDestroy();
    }
}
