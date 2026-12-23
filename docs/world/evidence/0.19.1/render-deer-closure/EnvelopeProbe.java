public class EnvelopeProbe {
  static void verify(double root,double geometry,double plane,double envelope){
    if(root>=plane||geometry<=plane||envelope<geometry)throw new AssertionError();
  }
  public static void main(String[] args) {
    verify(4.35+.5,107./16,5,7.5);
    verify(2.45/2+.5,50./16,2,5);
    System.out.println("Deerclops plane y=5 and Eye of Cthulhu plane against tail at 2: root boxes excluded; authored geometry crosses plane; finite adjusted envelopes include it.");
  }
}
