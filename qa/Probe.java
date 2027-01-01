package ceprobe;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.*;
import net.minecraft.server.MinecraftServer;
import com.zurrtum.create.foundation.fluid.FluidHelper;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import com.zurrtum.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.mayaqq.createestrogen.Centrifuge;
import java.nio.file.*;
import java.util.Set;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.server.level.*;
import com.zurrtum.create.content.fluids.spout.FillingBySpout;
import com.zurrtum.create.content.fluids.transfer.GenericItemEmptying;
import com.zurrtum.create.content.logistics.box.PackageItem;
import com.zurrtum.create.content.processing.basin.*;
import com.zurrtum.create.content.kinetics.deployer.ItemApplicationInput;
import com.zurrtum.create.AllRecipeTypes;
import com.zurrtum.create.client.ponder.foundation.PonderIndex;
import com.zurrtum.create.client.ponder.foundation.ui.PonderUI;
public class Probe implements ClientModInitializer {
 static int start, ct, st; static boolean opened, done; static volatile boolean failed,reloading; static volatile int serverDone;
 static BlockPos pos; static String save="Bench"+System.currentTimeMillis();
 static void log(Object s){System.out.println("CEPROBE "+s);}
 static final boolean PERF=Boolean.getBoolean("ceprobe.perf");
 static final boolean CACHE=Boolean.getBoolean("ceprobe.cache");
 static void measure(String name,int loops,Runnable reset,Runnable action,Runnable verify){
  var bean=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
  long[] time=new long[13],alloc=new long[13];
  for(int r=-12;r<time.length;r++){
   reset.run();
   long before=bean.getCurrentThreadAllocatedBytes(),start=System.nanoTime();
   for(int i=0;i<loops;i++)action.run();
   long elapsed=System.nanoTime()-start,bytes=bean.getCurrentThreadAllocatedBytes()-before;
   verify.run();
   if(r>=0){time[r]=elapsed;alloc[r]=bytes;}
  }
  java.util.Arrays.sort(time);java.util.Arrays.sort(alloc);
  log("PERF "+name+" ns/op="+time[6]/loops+" bytes/op="+alloc[6]/loops+" loops="+loops);
 }
 static void profileMachine(ServerLevel world,ServerPlayer player){
  var machine=(Centrifuge.Machine)world.getBlockEntity(pos);
  var input=((com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity)world.getBlockEntity(pos.below())).getTankInventory();
  var output=((com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity)world.getBlockEntity(pos.above())).getTankInventory();
  var a=input.getFluid().copy();var b=output.getFluid().copy();
  var water=new FluidStack(net.minecraft.world.level.material.Fluids.WATER,81000);
  Runnable fill=()->input.setFluid(a.copyWithAmount(162000));
  try{
   measure("production",1500,()->{fill.run();output.setFluid(b.copyWithAmount(8100));},machine::tick,()->{
    require(input.getFluid().getAmount()==40500 && output.getFluid().getAmount()==129600,"production rate");
   });
   measure("blocked",3000,()->{fill.run();output.setFluid(water.copy());},machine::tick,()->{
    require(input.getFluid().getAmount()==162000 && output.getFluid().getAmount()==81000,"blocked loss");
   });
   measure("wrong_input",3000,()->{input.setFluid(water.copy());output.setFluid(FluidStack.EMPTY);},machine::tick,()->{
    require(input.getFluid().getAmount()==81000 && output.isEmpty(),"wrong input processed");
   });
   measure("empty",3000,()->input.setFluid(FluidStack.EMPTY),machine::tick,()->require(output.isEmpty(),"empty output"));
   var patch=player.getOffhandItem();
   measure("patch",8000,()->{},()->patch.getItem().inventoryTick(patch,world,player,EquipmentSlot.OFFHAND),()->{});
  }finally{input.setFluid(a.copy());output.setFluid(b.copy());input.markDirty();output.markDirty();}
  machine.tick();
  require(input.getFluid().getAmount()==a.getAmount()-81 && output.getFluid().getAmount()==b.getAmount()+81,"resume");
  log("PERF RESUME PASS");
 }
 static void profileRender(Minecraft mc)throws Exception{
  var machine=(Centrifuge.Machine)mc.level.getBlockEntity(pos);
  var renderer=mc.getBlockEntityRenderDispatcher().getRenderer(machine);
  var state=renderer.createRenderState();
  var camera=mc.player.position();
  measure("render_extract",4000,()->{},()->renderer.extractRenderState(machine,state,.5f,camera,null),()->{});
  if(!CACHE)return;
  var next=renderer.createRenderState();
  renderer.extractRenderState(machine,next,.5f,camera,null);
  for(String side:new String[]{"lower","upper"}){
   var field=state.getClass().getDeclaredField(side);field.setAccessible(true);
   Object first=field.get(state);
   var tank=((com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity)mc.level.getBlockEntity(side.equals("lower")?pos.below():pos.above())).getTankInventory();
   var saved=tank.getFluid();
   log("window "+side+" fluid="+BuiltInRegistries.FLUID.getKey(saved.getFluid())+" patch="+saved.getComponentChanges()+" reused="+(first==field.get(next)));
   require(first!=null && first==field.get(next),"not reused "+side);
   try{
    tank.setFluid(FluidStack.EMPTY);
    renderer.extractRenderState(machine,next,.5f,camera,null);require(field.get(next)==null,"stale empty "+side);
    tank.setFluid(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,81000));
    renderer.extractRenderState(machine,next,.5f,camera,null);require(field.get(next)!=null && field.get(next)!=first,"stale water "+side);
   }finally{tank.setFluid(saved);}
   renderer.extractRenderState(machine,next,.5f,camera,null);require(field.get(next)==first,"not restored "+side);
  }
  log("WINDOW REUSE / EMPTY / WATER / RESTORE PASS");
 }
 static void require(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void shot(Minecraft mc,String name){Screenshot.grab(mc.gameDirectory, save+name+".png",mc.gameRenderer.mainRenderTarget(),1,Probe::log);}
 public void onInitializeClient(){
  ClientTickEvents.END_CLIENT_TICK.register(mc->{try{client(mc);}catch(Throwable e){log("CLIENT TEST FAILURE");e.printStackTrace();failed=true;}});
  ServerTickEvents.END_SERVER_TICK.register(server->{if(!failed)try{server(server);}catch(Throwable e){log("SERVER TEST FAILURE");e.printStackTrace();failed=true;}});
 }
 static void client(Minecraft mc)throws Exception{
  if(done)return;
  if(failed||Files.exists(Path.of("close.txt"))){done=true;mc.stop();return;}
  if(!opened){if(mc.gui.overlay()!=null)return;
   if(++start%40==0)log("Screen: "+mc.gui.screen());
   if(start<25)return;
   if(!(mc.gui.screen() instanceof TitleScreen)&&start<130)return;
   opened=true;log("Creating "+save);
   var settings=new LevelSettings(save,GameType.CREATIVE,new LevelSettings.DifficultySettings(Difficulty.PEACEFUL,false,false),true,WorldDataConfiguration.DEFAULT);
   mc.createWorldOpenFlows().createFreshLevel(save,settings,new WorldOptions(452,false,false),WorldPresets::createTestWorldDimensions,new TitleScreen());return;
  }
  if(reloading && mc.level==null && ++start%30==0){
   var screen=mc.gui.screen();
   if(screen!=null){
    log("reopen screen "+screen+" "+screen.getTitle()+" "+screen.children().stream().filter(b->b instanceof net.minecraft.client.gui.components.Button).map(b->((net.minecraft.client.gui.components.Button)b).getMessage()).toList());
    if(screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen)
     for(var w:screen.children())if(w instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(net.minecraft.network.chat.Component.translatable("selectWorld.backupJoinSkipButton").getString())){
      b.onPress(new net.minecraft.client.input.KeyEvent(257,0,0));break;
     }
   }
   if(start>400)throw new AssertionError("reopen timeout");
  }
  if(mc.level==null||mc.player==null||mc.gui.overlay()!=null)return;
  ct++;
  if(ct==75){
   var gui=new CreativeModeInventoryScreen(mc.player,mc.level.enabledFeatures(),true);mc.gui.setScreen(gui);
   for(String name:new String[]{"estrogen:estrogen","createestrogen:main"}){
    var tab=BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse(name));
    log(name+" displayed="+tab.shouldDisplay()+" count="+tab.getDisplayItems().size()+" search="+tab.getSearchTabDisplayItems().size());
    require(tab.shouldDisplay() && tab.getDisplayItems().size()==(name.startsWith("create")?26:8)
        && tab.getSearchTabDisplayItems().size()==tab.getDisplayItems().size(),name);
    var pages=(net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen)(Object)gui;
    pages.setSelectedTab(tab);require(pages.getSelectedTab()==tab,"tab not selected");log("page="+pages.getCurrentPage()+"/"+pages.getPageCount());
   }
  }
  if(ct==110){
   var pages=(net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen)(Object)mc.gui.screen();
   require(pages.getSelectedTab()==BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse("createestrogen:main")),"page reset");
   shot(mc,"-inventory");
  }
  if(ct==145)mc.gui.setScreen(null);
  if(ct==180)shot(mc,"-machine1");
  if(ct==203)shot(mc,"-machine");
  if(ct==207 && PERF)profileRender(mc);
  if(ct==213)mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
  if(ct==245)shot(mc,"-wear");
  if(ct==260){
    mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
    var id=Identifier.parse("createestrogen:centrifuge");
    var scenes=PonderIndex.getSceneAccess().compile(id);
    log("PONDER SCENES "+scenes.stream().map(s->s.getTitle()).toList());require(scenes.size()==2,"Ponder missing");
    var machine=block("createestrogen:centrifuge").getBlock();
    require(scenes.getFirst().getLevel().getBlockState(new BlockPos(2,1,2)).is(machine),"rotor intro");
    var demo=scenes.getLast().getLevel();
    require(demo.getBlockState(new BlockPos(2,3,2)).is(machine),"rotor demo");
    for(int y:new int[]{1,4}){
     var tank=(com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity)demo.getBlockEntity(new BlockPos(2,y,2));
     var shown=tank.getTankInventory().getFluid();
     log("PONDER tank "+y+" "+shown.getAmount()+" "+shown.getFluid());
     require(shown.getAmount()>0 && shown.isOf(BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:"+(y==1?"filtrated_horse_urine":"liquid_estrogen")))),"tank contents "+y);
    }
    mc.gui.setScreen(PonderUI.of(id));
  }
  if(ct==340)shot(mc,"-ponder");
  if(ct==350){
   var method=PonderUI.class.getDeclaredMethod("scroll",boolean.class);method.setAccessible(true);method.invoke(mc.gui.screen(),true);
  }
  if(ct==510)shot(mc,"-ponder2");
  if(ct==530)mc.gui.setScreen(null);
  if(ct>=535 && serverDone==1 && !reloading){
    log("saving "+save);
    mc.disconnect(new TitleScreen(),false);
    st=0;reloading=true;serverDone=0;
    mc.createWorldOpenFlows().openWorld(save,()->{log("failed load");failed=true;});return;
  }
  if(reloading && serverDone==2){log("TEST COMPLETE");done=true;mc.stop();}
  if(ct>1250)throw new AssertionError("timeout waiting for server: "+st);
 }
 static net.minecraft.world.level.block.state.BlockState block(String id){return BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)).defaultBlockState();}
 static Item item(String id){return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));}
 static void cauldrons(ServerLevel world,ServerPlayer player){
  var hand=InteractionHand.MAIN_HAND;
  var p=pos.west(3).below();
  var hit=new BlockHitResult(Vec3.atCenterOf(p),Direction.UP,p,false);
  for(String n:new String[]{"horse_urine","filtrated_horse_urine","liquid_estrogen"}){
   var fluid=BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:"+n));
   var bucket=fluid.getBucket();
   var full=block("estrogen:"+n+"_cauldron").getBlock();
   world.setBlockAndUpdate(p,Blocks.CAULDRON.defaultBlockState());
   var spout=com.zurrtum.create.api.behaviour.spouting.BlockSpoutingBehaviour.get(world,p);
   var enough=new FluidStack(fluid,81000);
   require(spout.fillBlock(world,p,null,enough.copyWithAmount(80999),false)==0,"short bucket "+n);
   require(spout.fillBlock(world,p,null,enough,true)==81000 && world.getBlockState(p).is(Blocks.CAULDRON),"simulated "+n);
   require(spout.fillBlock(world,p,null,enough,false)==81000 && world.getBlockState(p).is(full),"cauldron "+n);
   var drops=net.minecraft.world.level.block.Block.getDrops(world.getBlockState(p),world,p,null);
   require(drops.size()==1&&drops.getFirst().is(Items.CAULDRON),"cauldron drops "+drops);
   player.setItemInHand(hand,new ItemStack(Items.BUCKET));
   player.gameMode.useItemOn(player,world,player.getItemInHand(hand),hand,hit);
   require(player.getMainHandItem().is(bucket)&&world.getBlockState(p).is(Blocks.CAULDRON),"take "+n);
   player.gameMode.useItemOn(player,world,player.getItemInHand(hand),hand,hit);
   require(player.getMainHandItem().is(Items.BUCKET)&&world.getBlockState(p).is(full),"return "+n);
   p=p.north();hit=new BlockHitResult(Vec3.atCenterOf(p),Direction.UP,p,false);
  }
  log("3 CAULDRONS SHORT / SIMULATE / SPOUT / LOOT / TAKE / RETURN PASS");
  for(String n:new String[]{"createestrogen:centrifuge","createestrogen:moth_seat","estrogen:cookie_jar","estrogen:moth_wool","estrogen:quilted_moth_wool","estrogen:estrogen_pill_block","estrogen:dream_block"}){
   var drops=net.minecraft.world.level.block.Block.getDrops(block(n),world,p,null);
   require(drops.size()==1&&drops.getFirst().is(item(n)),n+" drops "+drops);
  }
  log("7 BLOCK LOOT TABLES PASS");
 }
 static int cookies(ServerLevel level,BlockPos pos){
  var state=level.getBlockState(pos);
  return (Integer)state.getValue(state.getBlock().getStateDefinition().getProperty("cookies"));
 }
 static void interactions(ServerLevel world,ServerPlayer player) {
  var sheet=item("create:copper_sheet");var tank=item("create:fluid_tank");var pump=item("create:mechanical_pump");
  var input=CraftingInput.of(3,3,java.util.stream.Stream.of(sheet,tank,sheet,pump,item("create:precision_mechanism"),pump,sheet,tank,sheet).map(Item::getDefaultInstance).toList());
  var recipe=world.recipeAccess().getRecipeFor(RecipeType.CRAFTING,input,world).orElseThrow();
  require(recipe.value().assemble(input).is(item("createestrogen:centrifuge")),"centrifuge craft"); log("CENTRIFUGE CRAFT PASS");
  var hand=InteractionHand.MAIN_HAND;
  player.setGameMode(GameType.SURVIVAL);
  cauldrons(world,player);
  var jar=pos.west(1).below();var hit=new BlockHitResult(Vec3.atCenterOf(jar),Direction.UP,jar,false);
  Runnable click=()->player.gameMode.useItemOn(player,world,player.getItemInHand(hand),hand,hit);
  var cookie=item("estrogen:estrogen_chip_cookie");player.setItemInHand(hand,new ItemStack(cookie,17));
  for(int i=0;i<16;i++)click.run();
  require(cookies(world,jar)==16 && player.getMainHandItem().getCount()==1,"jar insert");
  click.run();require(cookies(world,jar)==16 && player.getMainHandItem().getCount()==1,"full jar");
  player.setItemInHand(hand,new ItemStack(Items.STICK));click.run();require(cookies(world,jar)==16,"jar stick");
  player.setItemInHand(hand,ItemStack.EMPTY);click.run();require(cookies(world,jar)==15 && player.getInventory().countItem(cookie)==1,"jar retrieve");
  log("JAR INSERT FULL OTHER RETRIEVE PASS");
  player.getInventory().clearContent();
  player.setItemInHand(hand,new ItemStack(Items.GLASS_BOTTLE));
  var horse=(net.minecraft.world.entity.animal.equine.Horse)BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:horse")).create(world,EntitySpawnReason.COMMAND);
  var callback=net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker();
  horse.setBaby(true);callback.interact(player,world,hand,horse,new EntityHitResult(horse));
  require(player.getMainHandItem().is(Items.GLASS_BOTTLE),"baby horse");
  horse.setBaby(false);callback.interact(player,world,hand,horse,new EntityHitResult(horse));
  var bottle=player.getMainHandItem();require(bottle.is(item("estrogen:horse_urine_bottle")),"horse bottle");
  var drain=GenericItemEmptying.emptyItem(world,bottle,false);
  require(drain.getFirst().getAmount()==20250 && drain.getFirst().isOf(BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:horse_urine"))) && drain.getSecond().is(Items.GLASS_BOTTLE),"drain");
  log("HORSE AND DRAIN PASS");
  var liquid=new FluidStack(BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:liquid_estrogen")),40500);
  var vanilla=new ItemStack(Items.COOKIE);int required=FillingBySpout.getRequiredAmountForItem(world,vanilla,liquid);
  require(required==20250,"spout requires "+required);
  var pill=FillingBySpout.fillItem(world,required,vanilla,liquid);
  require(pill.is(item("estrogen:estrogen_pill")) && liquid.getAmount()==20250 && vanilla.isEmpty(),"spout pill "+pill+" "+liquid+" "+vanilla);
  log("SPOUT PILL PASS");
  var caseItem=item("estrogen:estrogen_pill_block");
  var packed=PackageItem.containing(java.util.List.of(new ItemStack(caseItem),new ItemStack(Items.STONE,8)));
  require(BuiltInRegistries.ITEM.getKey(packed.getItem()).getNamespace().equals("createestrogen"),"pill box");
  var unpacked=PackageItem.getContents(packed).getStacks();
  require(unpacked.get(0).is(caseItem) && unpacked.get(1).is(Items.STONE) && unpacked.get(1).getCount()==8,"package inventory");
  var tied=PackageItem.containing(java.util.List.of(pill,new ItemStack(Items.STONE)));
  require(BuiltInRegistries.ITEM.getKey(tied.getItem()).getNamespace().equals("create"),"tie box");
  log("PILL BOX MAJORITY / TIE / CONTENTS PASS");
  var pack=CraftingInput.of(3,3,java.util.Collections.nCopies(9,pill));
  var result=world.recipeAccess().getRecipeFor(RecipeType.CRAFTING,pack,world).orElseThrow().value().assemble(pack);
  require(result.is(caseItem),"pill compression");
  var unpack=CraftingInput.of(1,1,java.util.List.of(result));
  var nine=world.recipeAccess().getRecipeFor(RecipeType.CRAFTING,unpack,world).orElseThrow().value().assemble(unpack);
  require(nine.is(pill.getItem()) && nine.getCount()==9,"pill decompression"); log("PILL 9:1:9 PASS");
  var grind=new SingleRecipeInput(new ItemStack(Items.PHANTOM_MEMBRANE));
  var fuzz=world.recipeAccess().getRecipeFor(AllRecipeTypes.MILLING,grind,world).orElseThrow().value().assemble(grind,world.getRandom()).getFirst();
  require(fuzz.is(item("estrogen:moth_fuzz")) && fuzz.getCount()==2,"milling");
  var deploy=new ItemApplicationInput(new ItemStack(Items.ELYTRA),fuzz);
  var wings=world.recipeAccess().getRecipeFor(AllRecipeTypes.DEPLOYING,deploy,world).orElseThrow().value().assemble(deploy,world.getRandom()).getFirst();
  require(wings.is(item("estrogen:moth_elytra")) && LivingEntity.canGlideUsing(wings,EquipmentSlot.CHEST),"wings");
  require(wings.isValidRepairItem(fuzz) && !wings.isValidRepairItem(ItemStack.EMPTY),"moth fuzz repair");
  player.setItemSlot(EquipmentSlot.CHEST,wings);
  player.setItemSlot(EquipmentSlot.LEGS,new ItemStack(item("estrogen:thigh_highs")));
  log("MILL AND DEPLOY WINGS PASS");
  var potion=new ItemStack(item("estrogen:gender_change_potion"));
  player.setItemInHand(hand,potion);
  var empty=potion.finishUsingItem(world,player);player.setItemInHand(hand,empty);
  require(empty.is(Items.GLASS_BOTTLE),"drink bottle "+empty);
  log("POTION BOTTLE PASS");
  var basinPos=pos.east(4).below();world.setBlockAndUpdate(basinPos,block("create:basin"));
  var basin=(BasinBlockEntity)world.getBlockEntity(basinPos);
  basin.itemCapability.setItem(0,new ItemStack(item("create:filter")));
  require(basin.fluidCapability.preciseInsert(drain.getFirst().copy(),Direction.UP),"basin input");
  var bin=new BasinInput(basin);
  var mix=world.recipeAccess().getRecipeFor(AllRecipeTypes.MIXING,bin,world).orElseThrow().value();
  require(mix.apply(bin),"mixing failed");
  var filtered=BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:filtrated_horse_urine"));
  require(basin.fluidCapability.count(new FluidStack(filtered,20250))==20250 && basin.itemCapability.countItem(item("createestrogen:used_filter"))==1,"basin products");
  log("MIXING 250mB AND USED FILTER PASS");
  var patch=new ItemStack(item("estrogen:estrogen_patch"));
  var effect=BuiltInRegistries.MOB_EFFECT.get(Identifier.parse("estrogen:estrogen")).orElseThrow();
  patch.getItem().inventoryTick(patch,world,player,EquipmentSlot.OFFHAND);
  require(!player.hasEffect(effect),"empty patch");
  var estrogen=liquid.copyWithAmount(81000);
  int volume=FillingBySpout.getRequiredAmountForItem(world,patch,estrogen);
  log("patch volume="+volume);
  require(volume==81000 && FillingBySpout.getRequiredAmountForItem(world,patch,drain.getFirst())<=0,"patch fluid requirement");
  var filled=FillingBySpout.fillItem(world,volume,patch,estrogen);
  require(filled.is(item("estrogen:estrogen_patch")) && estrogen.isEmpty(),"patch filling "+filled+" fluid "+estrogen);
  try(var inv=FluidHelper.getFluidInventory(filled)){require(inv.getStack(0).getAmount()==81000,"patch volume lost");}
  var once=filled.copy();
  for(int i=0;i<10;i++)once.getItem().inventoryTick(once,world,player,EquipmentSlot.OFFHAND);
  require(player.hasEffect(effect),"patch did not activate");
  try(var inv=FluidHelper.getFluidInventory(once)){require(inv.getStack(0).getAmount()==80919,"patch cost");}
  player.removeEffect(effect);
  log("EMPTY AND REPEATED PATCH EQUIP PASS");
  player.setItemInHand(InteractionHand.OFF_HAND,filled);
  log("PATCH SPOUT AND WRONG FLUID PASS");
  var partial=new ItemStack(Items.PAPER);
  for(int step=0;step<5;step++){
   for(String name:new String[]{"molten_slime","liquid_estrogen"}){
    var fluid=new FluidStack(BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:"+name)),20250);
    int q=FillingBySpout.getRequiredAmountForItem(world,partial,fluid);
    require(q==20250,"sequence "+step+" "+name+" "+q+" "+partial);
    partial=FillingBySpout.fillItem(world,q,partial,fluid);
   }
   var in=new ItemApplicationInput(partial,new ItemStack(Items.PAPER));
   partial=world.recipeAccess().getRecipeFor(AllRecipeTypes.DEPLOYING,in,world).orElseThrow().value().assemble(in,world.getRandom()).getFirst();
   if(step<4)require(partial.is(item("createestrogen:incomplete_estrogen_patches")),"sequence stopped early");
  }
  require(!partial.isEmpty()&&!partial.is(item("createestrogen:incomplete_estrogen_patches")),"uncompleted");
  log("15-STEP ASSEMBLY PASS "+partial);
  player.setGameMode(GameType.CREATIVE);
 }
 static java.util.concurrent.CompletableFuture<Void> packReload;
 static java.util.List<String> originalPacks;
 static int packStep;
 static void testReload(MinecraftServer server,ServerLevel world)throws Exception{
  if(packReload!=null){
   if(!packReload.isDone())return;
   packReload.join();
   var machine=(Centrifuge.Machine)world.getBlockEntity(pos);
   var in=((com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity)world.getBlockEntity(pos.below())).getTankInventory();
   var out=((com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity)world.getBlockEntity(pos.above())).getTankInventory();
   var raw=BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:filtrated_horse_urine"));
   var input=packStep==2?net.minecraft.world.level.material.Fluids.WATER:raw;
   int expected=packStep==1?162:packStep==2?243:81;
   in.setFluid(new FluidStack(input,8100));out.setFluid(FluidStack.EMPTY);
   machine.tick();
   require(in.getFluid().getAmount()==8100-expected && out.getFluid().getAmount()==expected &&
     out.getFluid().isOf(BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:liquid_estrogen"))),"pack reload step "+packStep+" actual "+out.getFluid().getAmount());
   log("DATA RELOAD "+packStep+" PASS rate="+expected);
   if(packStep==3){serverDone=2;return;}
  }
  var repo=server.getPackRepository();
  if(packStep==0){
   originalPacks=java.util.List.copyOf(repo.getSelectedIds());
   var root=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.DATAPACK_DIR);
   for(int i=1;i<=2;i++){
    var pack=root.resolve("probe"+i);
    var recipe=pack.resolve("data/createestrogen/recipe/centrifuging");
    Files.createDirectories(recipe);
    Files.writeString(pack.resolve("pack.mcmeta"),"""
      {"pack":{"description":"QA","min_format":121,"max_format":121}}
      """);
    Files.writeString(recipe.resolve(i==1?"liquid_estrogen.json":"probe_water.json"),"""
      {"type":"createestrogen:centrifuging","ingredients":[{"fluid":"%s","amount_per_tick":%d}],
       "result":{"fluid":"estrogen:liquid_estrogen","amount_per_tick":%d}}
      """.formatted(i==1?"estrogen:filtrated_horse_urine":"minecraft:water",81*(1+i),81*(1+i)));
   }
   repo.reload();
  }
  var packs=new java.util.ArrayList<>(originalPacks);
  if(++packStep<3)packs.add("file/probe"+packStep);
  packReload=server.reloadResources(packs);
 }
 static void server(MinecraftServer server)throws Exception{
  if(server.getPlayerList().getPlayers().isEmpty()||serverDone>0)return;
  var player=server.getPlayerList().getPlayers().getFirst();var world=server.overworld();st++;
  if(reloading) {
    if(st==40){
      require(cookies(world,pos.west().below())==15,"cookie save");
      require(player.getItemBySlot(EquipmentSlot.CHEST).is(item("estrogen:moth_elytra")),"equipment save");
      var lower=FluidHelper.getFluidInventory(world,pos.below(),Direction.UP);var upper=FluidHelper.getFluidInventory(world,pos.above(),Direction.DOWN);
      int a=lower.getStack(0).getAmount(),b=upper.getStack(0).getAmount();
      require(a+b==81000 && b>8100 && Math.abs(((Centrifuge.Machine)world.getBlockEntity(pos)).getSpeed())==256,"reload production "+a+" "+b);
      var field=Class.forName("dev.mayaqq.createestrogen.ChangePotion").getDeclaredField("feminine");field.setAccessible(true);
      var type=(net.fabricmc.fabric.api.attachment.v1.AttachmentType<Boolean>)field.get(null);
      require(((net.fabricmc.fabric.api.attachment.v1.AttachmentTarget)player).getAttachedOrElse(type,false),"potion state lost");
      try(var inv=FluidHelper.getFluidInventory(player.getOffhandItem())){require(inv.getStack(0).getAmount()==81000,"patch save");}
      log("RELOAD COOKIES EQUIPMENT POTION PATCH AND MACHINE PASS "+a+" "+b);
      var removed=upper.getStack(0).copy();require(upper.preciseExtract(removed,Direction.DOWN),"extract");
      require(upper.preciseInsert(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,81000),Direction.DOWN),"obstruct");
      blocked=a;
      player.setGameMode(GameType.SURVIVAL);
      var active=BuiltInRegistries.MOB_EFFECT.get(Identifier.parse("estrogen:estrogen")).orElseThrow();
      player.addEffect(new net.minecraft.world.effect.MobEffectInstance(active,300,1));
    }
    if(st==190){
      try(var inv=FluidHelper.getFluidInventory(player.getOffhandItem())){require(inv.getStack(0).getAmount()==81000,"wasted on tier II");}
      var active=BuiltInRegistries.MOB_EFFECT.get(Identifier.parse("estrogen:estrogen")).orElseThrow();
      player.removeEffect(active);
      var lower=FluidHelper.getFluidInventory(world,pos.below(),Direction.UP);var upper=FluidHelper.getFluidInventory(world,pos.above(),Direction.DOWN);
      require(lower.getStack(0).getAmount()==blocked && upper.getStack(0).getAmount()==81000,"blocked loss");
      require(upper.preciseExtract(upper.getStack(0).copy(),Direction.DOWN),"unblock");
      var motor=(CreativeMotorBlockEntity)world.getBlockEntity(pos.east().below());motor.generatedSpeed.setValue(-256);motor.updateGeneratedRotation();
      log("BLOCKED OUTPUT AND TIER II PASS");
    }
    if(st==340){
      var active=BuiltInRegistries.MOB_EFFECT.get(Identifier.parse("estrogen:estrogen")).orElseThrow();
      require(player.hasEffect(active),"offhand inactive");
      try(var inv=FluidHelper.getFluidInventory(player.getOffhandItem())){int n=inv.getStack(0).getAmount();require(n==80919 || n==80838,"patch drain "+n);}
      var lower=FluidHelper.getFluidInventory(world,pos.below(),Direction.UP);var upper=FluidHelper.getFluidInventory(world,pos.above(),Direction.DOWN);
      require(lower.getStack(0).getAmount()+upper.getStack(0).getAmount()==blocked && upper.getStack(0).getAmount()>0 && ((Centrifuge.Machine)world.getBlockEntity(pos)).getSpeed()>0,"reverse production");
      log("REVERSE ROTATION AND PATCH DRAIN PASS");
      if(PERF)profileMachine(world,player);
      if(!CACHE)serverDone=2;
    }
    if(CACHE && st>=340)testReload(server,world);
    return;
  }
  if(st==15){
   long count=server.getRecipeManager().getRecipes().stream().filter(h->h.id().identifier().getNamespace().equals("createestrogen")).count();log("world recipes="+count);require(count==31,"missing recipes "+count);
   pos=player.blockPosition().offset(0,1,5);
   for(int x=-4;x<=4;x++)for(int z=-6;z<=2;z++)world.setBlockAndUpdate(pos.offset(x,-2,z),Blocks.SMOOTH_STONE.defaultBlockState());
   player.teleportTo(world,pos.getX()+1.5,pos.getY()-1,pos.getZ()-4.5,Set.of(),11f,6f,false);
   world.setBlockAndUpdate(pos.below(),block("create:fluid_tank"));world.setBlockAndUpdate(pos.above(),block("create:fluid_tank"));
   world.setBlockAndUpdate(pos,block("createestrogen:centrifuge"));world.setBlockAndUpdate(pos.east(),block("create:cogwheel").setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
   world.setBlockAndUpdate(pos.east().below(),block("create:creative_motor").setValue(BlockStateProperties.FACING,Direction.UP));
   world.setBlockAndUpdate(pos.west(2).below(),block("createestrogen:moth_seat"));world.setBlockAndUpdate(pos.west(1).below(),block("estrogen:cookie_jar"));
   log("placed rig at "+pos);
   var effect=BuiltInRegistries.MOB_EFFECT.get(Identifier.parse("estrogen:estrogen")).orElseThrow();
   for(String name:new String[]{"estrogen_pill","crystal_estrogen_pill","estrogen_chip_cookie"}){
    var stack=BuiltInRegistries.ITEM.getValue(Identifier.parse("estrogen:"+name)).getDefaultInstance();
    stack.finishUsingItem(world,player);var active=player.getEffect(effect);
    require(active!=null && active.getDuration()==6000 && active.getAmplifier()==(name.startsWith("crystal")?1:0),name);
    player.removeEffect(effect);log("effect passed: "+name);
   }
   for(String n:new String[]{"horse_urine","filtrated_horse_urine","liquid_estrogen","molten_amethyst","molten_slime","testosterone_mixture","gender_fluid"}){
    var fluid=BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:"+n));
    var filled=fluid.getBucket().getDefaultInstance();
    require(filled.is(BuiltInRegistries.ITEM.getValue(Identifier.parse("estrogen:"+n+"_bucket"))) && FluidHelper.hasFluidInventory(filled),"bucket: "+n);
   }
   log("7 BUCKETS PASS");
   interactions(world,player);
  }
  if(st==27){
   require(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER)==0,"fall damage");
   var motor=(CreativeMotorBlockEntity)world.getBlockEntity(pos.east().below());motor.generatedSpeed.setValue(128);motor.updateGeneratedRotation();
   var input=FluidHelper.getFluidInventory(world,pos.below(),Direction.UP);var fluid=BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:filtrated_horse_urine"));
   require(input.preciseInsert(new FluidStack(fluid,81000),Direction.UP),"fill failed");input.markDirty();
  }
  if(st==55||st==95||st==155){
   var machine=(Centrifuge.Machine)world.getBlockEntity(pos);var motor=(CreativeMotorBlockEntity)world.getBlockEntity(pos.east().below());
   var lower=FluidHelper.getFluidInventory(world,pos.below(),Direction.UP);var upper=FluidHelper.getFluidInventory(world,pos.above(),Direction.DOWN);
   int a=lower.getStack(0).getAmount(), b=upper.getStack(0).getAmount();log("tick="+st+" motor="+motor.getSpeed()+" centrifuge="+machine.getSpeed()+" lower="+a+" upper="+b);
   if(st==55){require(a==81000 && b==0,"low speed loss");motor.generatedSpeed.setValue(256);motor.updateGeneratedRotation();}
   if(st==155){require(Math.abs(machine.getSpeed())==256 && b>0 && a+b==81000 && upper.getStack(0).isOf(BuiltInRegistries.FLUID.getValue(Identifier.parse("estrogen:liquid_estrogen"))),"production failed");serverDone=1;log("MACHINE PASS");}
  }
 }
 static int blocked;
}
