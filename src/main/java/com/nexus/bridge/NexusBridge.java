package com.nexus.bridge;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Mod("nexusbridge")
public class NexusBridge {
 private static final int PORT=8765;
 private static final Gson GSON=new Gson();
 private static final AtomicBoolean RUNNING=new AtomicBoolean(true);
 private static volatile long until=0;
 private static volatile boolean f,b,l,r,j,sh,sp, mining;
 private static volatile BlockPos miningPos;
 public NexusBridge(){ MinecraftForge.EVENT_BUS.register(this); Thread t=new Thread(this::serverLoop,"NEXUS-Bridge"); t.setDaemon(true); t.start(); }
 private void serverLoop(){
  try(ServerSocket ss=new ServerSocket()){
   ss.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),PORT)); ss.setSoTimeout(1000);
   while(RUNNING.get()) try(Socket s=ss.accept()){
    s.setSoTimeout(6000);
    BufferedReader rd=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.UTF_8));
    BufferedWriter wr=new BufferedWriter(new OutputStreamWriter(s.getOutputStream(),StandardCharsets.UTF_8));
    String line=rd.readLine(); JsonObject req=JsonParser.parseString(line==null?"{}":line).getAsJsonObject();
    CompletableFuture<JsonObject> cf=new CompletableFuture<>();
    Minecraft.getInstance().execute(()->{try{cf.complete(handle(req));}catch(Throwable e){cf.complete(err(e.toString()));}});
    JsonObject res;
    try{res=cf.get(5,TimeUnit.SECONDS);}catch(Exception e){res=err("Client tick timeout: "+e);}
    wr.write(GSON.toJson(res)); wr.newLine(); wr.flush();
   }catch(SocketTimeoutException ignored){}catch(Exception e){System.err.println("[NEXUS] "+e);}
  }catch(IOException e){System.err.println("[NEXUS] Bridge start failed: "+e);}
 }
 private static JsonObject ok(){JsonObject o=new JsonObject();o.addProperty("ok",true);return o;}
 private static JsonObject err(String s){JsonObject o=ok();o.addProperty("ok",false);o.addProperty("error",s);return o;}
 private static String str(JsonObject o,String k,String d){return o.has(k)?o.get(k).getAsString():d;}
 private JsonObject handle(JsonObject q){
  String cmd=str(q,"cmd","");
  if(cmd.equals("ping")){JsonObject o=ok();o.addProperty("mod","nexusbridge");o.addProperty("mc","1.20.1");return o;}
  if(cmd.equals("state"))return state();
  if(cmd.equals("stop")){clear();return ok();}
  if(cmd.equals("action"))return action(q.has("action")?q.getAsJsonObject("action"):new JsonObject());
  return err("Unknown command "+cmd);
 }
 private JsonObject state(){
  Minecraft mc=Minecraft.getInstance(); LocalPlayer p=mc.player; JsonObject o=ok();
  o.addProperty("connected",p!=null&&mc.level!=null); o.addProperty("screen",mc.screen==null?"game":mc.screen.getClass().getSimpleName());
  if(p==null||mc.level==null)return o;
  o.addProperty("x",p.getX());o.addProperty("y",p.getY());o.addProperty("z",p.getZ());
  o.addProperty("health",p.getHealth());o.addProperty("food",p.getFoodData().getFoodLevel());
  o.addProperty("yaw",p.getYRot());o.addProperty("pitch",p.getXRot());o.addProperty("on_ground",p.onGround());
  o.addProperty("slot",p.getInventory().selected+1);o.addProperty("dimension",mc.level.dimension().location().toString());
  HitResult h=mc.hitResult;
  if(h instanceof BlockHitResult bh){BlockPos pos=bh.getBlockPos();o.addProperty("target","block");o.addProperty("block",mc.level.getBlockState(pos).getBlock().toString());o.addProperty("bx",pos.getX());o.addProperty("by",pos.getY());o.addProperty("bz",pos.getZ());}
  else if(h instanceof EntityHitResult eh){Entity e=eh.getEntity();o.addProperty("target","entity");o.addProperty("entity",e.getType().toString());o.addProperty("entity_name",e.getName().getString());}
  else o.addProperty("target","none");
  return o;
 }
 private JsonObject action(JsonObject a){
  Minecraft mc=Minecraft.getInstance();LocalPlayer p=mc.player;
  if(p==null||mc.level==null||mc.gameMode==null)return err("Player/world not ready");
  clear();String type=str(a,"type","").toLowerCase();
  switch(type){
   case "move","combo":{
    boolean nf=false,nb=false,nl=false,nr=false,nj=false,ns=false,nsp=false;
    if(type.equals("move")){String k=str(a,"key","w").toLowerCase();switch(k){case "w":nf=true;break;case "s":nb=true;break;case "a":nl=true;break;case "d":nr=true;break;case "space":nj=true;break;case "shift":ns=true;break;case "ctrl":nsp=true;break;default:return err("Unsupported move key "+k);}}
    else {if(!a.has("keys")||!a.get("keys").isJsonArray())return err("combo requires keys");for(JsonElement el:a.getAsJsonArray("keys")){switch(el.getAsString().toLowerCase()){case "w":nf=true;break;case "s":nb=true;break;case "a":nl=true;break;case "d":nr=true;break;case "space":nj=true;break;case "shift":ns=true;break;case "ctrl":nsp=true;break;default:return err("Unsupported combo key");}}}
    int ms=Math.max(80,Math.min(1500,(int)(a.has("duration")?a.get("duration").getAsDouble()*1000:400)));
    f=nf;b=nb;l=nl;r=nr;j=nj;sh=ns;sp=nsp;until=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(ms);
    JsonObject o=ok();o.addProperty("duration_ms",ms);return o;
   }
   case "look":{float dx=a.has("dx")?a.get("dx").getAsFloat():0,dy=a.has("dy")?a.get("dy").getAsFloat():0;dx=Math.max(-500,Math.min(500,dx));dy=Math.max(-300,Math.min(300,dy));p.setYRot(p.getYRot()+dx*.15f);p.setXRot(Math.max(-90,Math.min(90,p.getXRot()+dy*.15f)));p.yRotO=p.getYRot();p.xRotO=p.getXRot();return ok();}
   case "attack":{
    HitResult h=mc.hitResult;
    if(h instanceof EntityHitResult eh)mc.gameMode.attack(p,eh.getEntity());
    else if(h instanceof BlockHitResult bh){mc.gameMode.startDestroyBlock(bh.getBlockPos(),bh.getDirection());mining=true;miningPos=bh.getBlockPos();}
    JsonObject o=ok();o.addProperty("target",h==null?"none":h.getType().name());return o;
   }
   case "interact":{HitResult h=mc.hitResult;if(h instanceof BlockHitResult bh)mc.gameMode.useItemOn(p,net.minecraft.world.InteractionHand.MAIN_HAND,bh);else mc.gameMode.useItem(p,net.minecraft.world.InteractionHand.MAIN_HAND);return ok();}
   case "tap":{
    String k=str(a,"key","e").toLowerCase();
    switch(k){case "e":mc.setScreen(new InventoryScreen(p));break;case "esc":mc.setScreen(null);break;case "space":p.jumpFromGround();break;case "q":p.drop(false);break;default:if(k.matches("[1-9]"))p.getInventory().selected=Integer.parseInt(k)-1;else return err("Unsupported tap key "+k);}
    return ok();
   }
   case "hotbar":{int slot=Math.max(1,Math.min(9,a.has("slot")?a.get("slot").getAsInt():1));p.getInventory().selected=slot-1;return ok();}
   case "chat":{String text=str(a,"text","").replace("\n"," ").replace("\r"," ");if(text.isBlank())return err("Empty chat");if(text.length()>120)text=text.substring(0,120);p.connection.sendChat(text);return ok();}
   case "wait":return ok();
   default:return err("Unknown action "+type);
  }
 }
 private static void clear(){f=b=l=r=j=sh=sp=mining=false;miningPos=null;until=0;}
 @SubscribeEvent public void onClientTick(TickEvent.ClientTickEvent e){
  if(e.phase!=TickEvent.Phase.END)return;Minecraft mc=Minecraft.getInstance();LocalPlayer p=mc.player;if(p==null||mc.level==null){clear();return;}
  boolean active=System.nanoTime()<until;if(!active){f=b=l=r=j=sh=sp=false;}
  mc.options.keyUp.setDown(active&&f);mc.options.keyDown.setDown(active&&b);mc.options.keyLeft.setDown(active&&l);mc.options.keyRight.setDown(active&&r);
  mc.options.keyJump.setDown(active&&j);mc.options.keyShift.setDown(active&&sh);mc.options.keySprint.setDown(active&&sp);
  if(mining&&miningPos!=null&&mc.gameMode!=null){if(mc.hitResult instanceof BlockHitResult bh&&bh.getBlockPos().equals(miningPos))mc.gameMode.continueDestroyBlock(miningPos,bh.getDirection());else{mining=false;miningPos=null;}}
 }
}
