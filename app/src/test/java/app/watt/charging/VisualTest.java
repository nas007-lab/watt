package app.watt.charging;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=35,qualifiers="w392dp-h873dp-xhdpi")
public class VisualTest {
    Application app = RuntimeEnvironment.getApplication();
    void render(View v, int width, int height, String name) throws Exception {
        v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        v.layout(0,0,width,height);
        Bitmap b = Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        save(b,name);
    }
    void save(Bitmap b,String name) throws Exception {
        try(FileOutputStream file=new FileOutputStream(name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,file);}
    }
    void screen(Activity a,String name) throws Exception {
        render(a.findViewById(android.R.id.content),784,1650,name);
    }
    @Test public void previews() throws Exception {
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        Reading r = new Reading(71,1,2,4111,4476000,false);
        screen(main,"home");
        main.changed(r);
        screen(main,"power");
        PlacementActivity place = Robolectric.buildActivity(PlacementActivity.class).setup().get();
        screen(place,"placement");
        WattDream.Face face = new WattDream.Face(app);face.show(r);
        render(face,784,1650,"dream");
        View tile = WattWidget.views(app,r).apply(main,new FrameLayout(main));
        render(tile,320,140,"widget");
        Bitmap icons = Bitmap.createBitmap(576,168,Bitmap.Config.ARGB_8888);
        Canvas ic = new Canvas(icons);ic.drawColor(Color.BLACK);
        int x=12;
        for(int n:new int[]{0,1,2,7,9,10,11,15,18,23,31,33,45,56,60,78,88,96}){
          Drawable d = app.getDrawable(Monitor.smallIcon(app,new Reading(71,1,2,4000,250000*n,false)));
          d.setBounds(x,12,x+24,36);d.draw(ic);x+=31;
        }
        x=12;
        for(int n:new int[]{0,2,8,11,14,18,25,33,56}){
          Drawable d = app.getDrawable(Monitor.smallIcon(app,new Reading(71,1,2,4000,250000*n,false)));
          d.setBounds(x,63,x+51,114);d.draw(ic);x+=62;
        }
        save(icons,"icons");
        Bitmap live=Bitmap.createBitmap(784,1650,Bitmap.Config.ARGB_8888);
        Canvas canv=new Canvas(live);
        WallpaperArt art = new WallpaperArt();
        art.background(canv,784,1650,null);art.badge(canv,784,1650,2,r.lead(),8,0);
        save(live,"wall");
    }
}
