import net.quantum.armor.GestureToggle;
class GestureTest {
 public static void main(String[] args){
  var g=new GestureToggle();
  assert !g.tick(false,0);
  assert !g.tick(true,1);
  assert !g.tick(true,2);
  assert !g.tick(false,3);
  assert g.tick(true,4);
  assert !g.tick(true,5);
  assert !g.tick(false,6);
  assert !g.tick(true,7);
  assert !g.tick(false,8);
  assert !g.tick(true,24);
  assert !g.tick(false,25);
  assert g.tick(true,30);
  // holding crouch never re-triggers
  var h=new GestureToggle();
  assert !h.tick(true,100); for(int t=101;t<200;t++) assert !h.tick(true,t);
  assert GestureToggle.progress(0,true,0,49)==0;
  assert GestureToggle.progress(0,true,49,49)==1;
  assert GestureToggle.progress(1,false,49,49)==0;
  assert GestureToggle.progress(.5,false,12.25,49)==.25;
  // 0.1.2 cooldown: no new toggle until the clip finished
  assert GestureToggle.canToggle(false,0,49);
  assert !GestureToggle.canToggle(true,20,49);
  assert !GestureToggle.canToggle(true,48,49);
  assert GestureToggle.canToggle(true,49,49);
  assert !GestureToggle.canToggle(true,5,3);
  assert GestureToggle.canToggle(true,10,3);
  assert GestureToggle.canToggle(true,-5,49);
  System.out.println("Double-crouch, cooldown and animation-progress unit tests passed");
 }
}
