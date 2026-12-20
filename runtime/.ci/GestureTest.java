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
  assert GestureToggle.progress(0,true,0,49)==0;
  assert GestureToggle.progress(0,true,49,49)==1;
  assert GestureToggle.progress(1,false,49,49)==0;
  assert GestureToggle.progress(.5,false,12.25,49)==.25;
  System.out.println("Double-crouch and animation-progress unit tests passed");
 }
}
