package dev.riftstrata.matriarch;

/** Engine-independent path math. Columns are prisms with an ideal reflecting facet. */
final class PrismMath {
    record Point(double x, double y, double z) {
        Point add(Point p) { return new Point(x+p.x,y+p.y,z+p.z); }
        Point sub(Point p) { return new Point(x-p.x,y-p.y,z-p.z); }
        Point scale(double n) { return new Point(x*n,y*n,z*n); }
        double dot(Point p) { return x*p.x+y*p.y+z*p.z; }
        double lengthSq() { return dot(this); }
        Point unit() { double len=Math.sqrt(lengthSq()); return len < 1e-9 ? this : scale(1/len); }
    }
    private PrismMath() {}

    static Point reflected(Point incoming, Point normal) {
        Point n=normal.unit();
        return incoming.sub(n.scale(2*incoming.dot(n)));
    }

    static Point outgoing(Point from,Point facet,Point aim) {
        Point incoming=facet.sub(from).unit(), desired=aim.sub(facet).unit();
        return reflected(incoming,incoming.sub(desired)).unit();
    }

    static Point nearestOnSegment(Point p,Point from,Point to) {
        Point d=to.sub(from);
        double t=d.lengthSq()<1e-9 ? 0 : Math.min(1,Math.max(0,p.sub(from).dot(d)/d.lengthSq()));
        return from.add(d.scale(t));
    }

    static Point incidentSample(Point body,Point from,Point clippedEnd,double radius) {
        Point nearest=nearestOnSegment(body,from,clippedEnd);
        if (body.sub(nearest).lengthSq()>=radius*radius) return null;
        // Step inside the incident side of a terminal block-face coordinate.
        return nearest.add(from.sub(clippedEnd).unit().scale(.015));
    }

    static double segmentDistanceSq(Point p,Point from,Point to) {
        return p.sub(nearestOnSegment(p,from,to)).lengthSq();
    }
}
