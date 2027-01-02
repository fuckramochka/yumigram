package org.telegram.ui.Components.yumior;

/**
 * Allocation-free, dp-space motion model for the Yumior Depth wheel. The renderer
 * owns input arbitration, setting mutations and invalidation; this model owns only
 * persistent indexed bodies. Constants intentionally mirror ProfileGiftsView's
 * springs and the approved standalone Depth design, not a timed carousel.
 * Confined to the view/UI thread. Pose and contour output are reused by callers.
 */
public final class YumiorOrbitPhysics {
    private static final float TAU = (float) (Math.PI * 2), FRONT = TAU / 4;
    private static final float CRUISE = .35f, SPIN_DECAY = .55f, ORBIT_DECAY = .9f, MAX_SPIN = 8f;
    private static final float ROLL = -.04f, ROLL_COS = (float)Math.cos(ROLL), ROLL_SIN = (float)Math.sin(ROLL);
    private static final float DEPTH_COS = (float)Math.cos(Math.toRadians(26));
    public static final int CONTOUR_POINTS = 49;
    private static final int SEGMENTS = CONTOUR_POINTS - 1;
    // Fixed contour sampling angles and their harmonic basis: no 48×5 trig calls per bubble per draw.
    private static final float[][] SIN = new float[4][SEGMENTS], COS = new float[4][SEGMENTS];
    static {
        for (int k=1;k<=4;k++) for (int j=0;j<SEGMENTS;j++) {
            double a=j*(Math.PI*2)/SEGMENTS*k;
            SIN[k-1][j]=(float)Math.sin(a); COS[k-1][j]=(float)Math.cos(a);
        }
    }

    /** Live, read-only to the renderer. x/y/size are dp, zoom/depth dimensionless. */
    public static final class Pose {
        public final int index;
        public float x, y, homeX, homeY, size, zoom, depth, angle;
        public boolean held, returning;
        private float tx, ty, modelZoom;
        private Pose(int index) { this.index = index; }
    }
    /** Reusable actual-contour envelope. The View uses the same mathematics for
     * tangential update stretch, while the model fits interactive bodies itself. */
    public static final class Envelope {
        public static final float STROKE_PAD_DP = 2f;
        private float minX, maxX, minY, maxY;

        public void set(float[] xy) { setTransformed(xy, 0f, 1f, 1f); }

        public void setTransformed(float[] xy, float tangentRadians, float along, float across) {
            if (xy == null || xy.length < CONTOUR_POINTS * 2) throw new IllegalArgumentException("contour buffer");
            float c = (float)Math.cos(tangentRadians), s = (float)Math.sin(tangentRadians);
            minX = minY = Float.POSITIVE_INFINITY;
            maxX = maxY = Float.NEGATIVE_INFINITY;
            for (int i = 0; i < CONTOUR_POINTS * 2; i += 2) {
                float x = xy[i], y = xy[i + 1];
                float a = (c*x + s*y) * along, b = (-s*x + c*y) * across;
                float tx = c*a - s*b, ty = s*a + c*b;
                minX = Math.min(minX, tx); maxX = Math.max(maxX, tx);
                minY = Math.min(minY, ty); maxY = Math.max(maxY, ty);
            }
        }

        private static float padding(float start, float end) {
            return Math.min(STROKE_PAD_DP, Math.max(0f, (end - start) * .20f));
        }
        public float fitRadius(float desired, float left, float top, float right, float bottom) {
            float px = padding(left, right), py = padding(top, bottom);
            float rw = Math.max(.001f, right - left - 2f*px) / Math.max(.001f, maxX-minX);
            float rh = Math.max(.001f, bottom - top - 2f*py) / Math.max(.001f, maxY-minY);
            return Math.max(.001f, Math.min(desired, Math.min(rw, rh)));
        }
        public float fitX(float x, float radius, float left, float right) {
            float p = padding(left, right);
            return fitCenter(x, left+p-minX*radius, right-p-maxX*radius);
        }
        public float fitY(float y, float radius, float top, float bottom) {
            float p = padding(top, bottom);
            return fitCenter(y, top+p-minY*radius, bottom-p-maxY*radius);
        }
        /** Decorative ring keeps its real orbit center; shrink only the stretched
         * membrane as it approaches an edge. The normal hit shape is unchanged. */
        public float radiusAtCenter(float desired, float x, float y, float left, float top, float right, float bottom) {
            float px = padding(left, right), py = padding(top, bottom);
            float cap = fitRadius(desired, left, top, right, bottom);
            if (minX < 0f) cap = Math.min(cap, (x-left-px)/-minX);
            if (maxX > 0f) cap = Math.min(cap, (right-px-x)/maxX);
            if (minY < 0f) cap = Math.min(cap, (y-top-py)/-minY);
            if (maxY > 0f) cap = Math.min(cap, (bottom-py-y)/maxY);
            return Math.max(.001f, cap);
        }
        private static float fitCenter(float center, float min, float max) {
            return min <= max ? clamp(center, min, max) : (min+max)*.5f;
        }
    }

    /** Respect all centers in a compact ring, rather than hiding a far bubble
     * behind a foreground hit. Normal phone widths keep the original 65dp. */
    static float responsiveDiameter(float width, float radiusY, int count) {
        if (count <= 1) return Math.min(65f, Math.max(30f, width*.72f));
        float sin = (float)Math.sin(Math.PI / count);
        float horizontal = (width - 8f) / (94f/65f + .86f/sin);
        float vertical = (2f*radiusY*sin - 4f)/.86f;
        return Math.max(30f, Math.min(65f, Math.min(horizontal, vertical)));
    }

    private static final class Body {
        final Pose pose;
        float phase, angularOffset, angularVelocity, heldAngle;
        float dragX, dragY, grabX, grabY;
        float offsetX, offsetY, vx, vy;
        float pullX, pullY, pullVX, pullVY, liquidVX, liquidVY, lastX, lastY;
        float scale = 1, scaleV, stretchX = 1, stretchY = 1;
        float dentX, dentY, dentTargetX, dentTargetY;
        boolean held, returning, launched;
        Body(int index, float phase) { pose = new Pose(index); this.phase = phase; }
    }
    private final Body[] bodies;
    private final float[] hitContour = new float[CONTOUR_POINTS * 2], fitContour = new float[CONTOUR_POINTS * 2];
    private final Envelope fitEnvelope = new Envelope();
    private final float[] contourBase = new float[SEGMENTS];
    private int contourTimeBits;
    private boolean contourReduced, contourBaseReady;
    // Lazily created only by the QA renderer; normal draws allocate no batch.
    private float[] batchParams;
    private boolean nativeContourUnavailable;
    private int selected, heldIndex = -1;
    private boolean reduced, spinning, hasSpinTarget;
    private float spin, spinStart, spinVelocity, spinTarget, animationTime;
    private float width = 390, height = 183, top = -52, bottom = 255, cx, cy, rx, ry, diameter = 65f;

    public YumiorOrbitPhysics(int count, int selected) {
        if (count < 1 || count > 64) throw new IllegalArgumentException("orbit count");
        this.selected = mod(selected, count);
        bodies = new Body[count];
        for (int i=0; i<count; i++) bodies[i] = new Body(i, FRONT + (i-this.selected)*TAU/count);
        resize(width,height,bottom);
    }
    public int count() { return bodies.length; }
    public int selected() { return selected; }
    public boolean isReducedMotion() { return reduced; }
    public float centerX() { return cx; }
    public float centerY() { return cy; }
    public float radiusX() { return rx; }
    public float radiusY() { return ry; }
    public float viewWidth() { return width; }
    public float viewTop() { return top; }
    public float viewBottom() { return bottom; }
    public Pose pose(int i) { return bodies[i].pose; }

    /** Compatibility for pure fixtures and callers using the historical reserve. */
    public void resize(float width, float height, float bottom) {
        resize(width, height, -52f, bottom);
    }

    /** Geometry may be resized by Android layout. No artificial liquid impulse. */
    public void resize(float width, float height, float top, float bottom) {
        if (!finite(width) || !finite(height) || width <= 0 || height <= 0) return;
        this.width = width; this.height = height;
        this.top = finite(top) && top <= 0f ? top : 0f;
        this.bottom = finite(bottom) && bottom >= height ? bottom : height;
        ry = Math.min(Math.max(1,height*.32f),76);
        diameter = responsiveDiameter(width, ry, bodies.length);
        // Preserve the original 94dp horizontal reserve at the normal diameter.
        rx = Math.min(Math.max(1,(width - diameter*(94f/65f))/2),176);
        cx = width/2; cy = height*.49f;
        if (heldIndex >= 0) release(0,0,true);
        refreshAll();
        for (Body b : bodies) { b.lastX=b.pose.x; b.lastY=b.pose.y; }
    }

    public void setReducedMotion(boolean value) {
        if (reduced == value) return;
        reduced = value;
        // Keep the actual current orbit angles; remove velocity, stretch, dents.
        // Do not commit or change the player's selection. The held drag still works.
        if (value) {
            spinVelocity=0; hasSpinTarget=false;
            for (Body b : bodies) {
                if (!b.held) clearBody(b, true);
                else { b.pullVX=b.pullVY=b.pullX=b.pullY=b.liquidVX=b.liquidVY=0;
                    b.scale=1; b.scaleV=0; b.stretchX=b.stretchY=1;
                    b.dentX=b.dentY=b.dentTargetX=b.dentTargetY=0; }
            }
        }
        refreshAll();
        for (Body b : bodies) { b.lastX=b.pose.x; b.lastY=b.pose.y; }
    }

    /** Select by stable logical index. Animated recentering is optional. */
    public void select(int index, boolean animate) {
        finishActiveInput();
        selected = mod(index,bodies.length);
        float delta = wrap(FRONT-angle(bodies[selected]));
        spinVelocity=0;
        if (animate && !reduced) { spinTarget=spin+delta; hasSpinTarget=true; }
        else { spin=wrap(spin+delta); hasSpinTarget=false; }
        refreshAll();
        for (Body b:bodies) {b.lastX=b.pose.x;b.lastY=b.pose.y;}
    }
    /** Selection state only; this stops any deferred wheel motion but not cruise. */
    public void setSelected(int index) {
        selected=mod(index,bodies.length); spinVelocity=0; hasSpinTarget=false; refreshAll();
    }
    public int nearestFront() {
        int best=0; float distance=Float.POSITIVE_INFINITY;
        for (int i=0;i<bodies.length;i++) {
            float d=Math.abs(wrap(angle(bodies[i])-FRONT));
            if(d<distance){best=i;distance=d;}
        }
        return best;
    }

    /** Freeze the exact grabbed phase. Subsequent dx/dy are relative to DOWN. */
    public void begin(int index) {
        finishActiveInput();
        spinVelocity=0; hasSpinTarget=false;
        if(index<0 || index>=bodies.length) return;
        Body b=bodies[index]; refresh(b);
        b.heldAngle=b.pose.angle; b.grabX=b.dragX=b.pose.x; b.grabY=b.dragY=b.pose.y;
        b.held=true; b.returning=b.launched=false; b.vx=b.vy=0;
        b.lastX=b.dragX; b.lastY=b.dragY; heldIndex=index;
        refresh(b);
    }
    public void drag(float dx,float dy) {
        if(heldIndex<0 || !finite(dx) || !finite(dy)) return;
        Body b=bodies[heldIndex];
        b.dragX=soften(b.grabX+clamp(dx,-32,32),Math.min(20,width/2),Math.max(width/2,width-20));
        b.dragY=soften(b.grabY+dy,-70,Math.max(-70,Math.min(height+35,bottom-39)));
        b.stretchX=reduced?1:Math.min(1.52f,1+Math.abs(dx)/270);
        b.stretchY=reduced?1:Math.min(1.52f,1+Math.abs(dy)/270);
        refresh(b);
    }
    /** Tangential input momentum goes into orbit motion; perpendicular into return spring. */
    public void release(float vx,float vy,boolean cancelled) {
        if (heldIndex<0) return;
        Body b=bodies[heldIndex]; heldIndex=-1;
        vx=finite(vx)?clamp(vx,-10000,10000):0; vy=finite(vy)?clamp(vy,-10000,10000):0;
        // Start the spring from the actually rendered (edge-fitted) body,
        // not the raw finger center which can be beyond the viewport.
        float oldX=b.pose.x,oldY=b.pose.y;
        b.held=false; refresh(b);
        Pose p=b.pose;
        float t2=Math.max(1,p.tx*p.tx+p.ty*p.ty);
        float along=cancelled?0:(vx*p.tx+vy*p.ty)/t2;
        b.offsetX=oldX-p.homeX; b.offsetY=oldY-p.homeY;
        b.angularVelocity=cancelled?0:clamp(along,-MAX_SPIN,MAX_SPIN)-CRUISE;
        b.vx=cancelled?0:vx-p.tx*along; b.vy=cancelled?0:vy-p.ty*along;
        capVelocity(b);
        b.returning=true; b.launched=!cancelled;
        if(reduced)clearBody(b, true);
        refresh(b);
    }
    /** Horizontal scroll: spinBy() takes cumulative displacement since beginSpin(). */
    public void beginSpin() {
        if(heldIndex>=0)release(0,0,true);
        spinVelocity=0; hasSpinTarget=false; spinning=true; spinStart=spin;
    }
    public void spinBy(float dx) {
        if(!spinning||!finite(dx))return;
        spin=wrap(spinStart-dx/138); refreshAll();
    }
    /** A fling chooses the front body once on release; subsequent cruise is cosmetic. */
    public void endSpin(float vx,boolean cancelled) {
        if(!spinning)return;spinning=false; hasSpinTarget=false;
        spinVelocity=cancelled||reduced||!finite(vx)?0:clamp(-vx/138,-MAX_SPIN,MAX_SPIN);
        if(!cancelled)selected=nearestFront();
        refreshAll();
    }
    /** Clear active input and all transient velocities for detach/visibility changes. */
    public void stop() {
        // Retire while retaining the selected bubble's current angular anchor.
        // Displacements belong to the return spring, never to the permanent slot.
        spin=wrap(angle(bodies[selected])-bodies[selected].phase);
        heldIndex=-1; spinning=false; hasSpinTarget=false; spinVelocity=0;
        for(Body b:bodies){ b.held=false; clearBody(b, false); }
        refreshAll();
        for(Body b:bodies){b.lastX=b.pose.x;b.lastY=b.pose.y;}
    }
    private void finishActiveInput(){ if(heldIndex>=0)release(0,0,true); spinning=false; }

    /**
     * Advance one actual frame. Large elapsed pauses never launch catch-up loops;
     * springs integrate max 1/30 sec. Raw sample velocity uses the original interval.
     */
    public void step(float elapsedSeconds) {
        if(reduced || !finite(elapsedSeconds) || elapsedSeconds<=0) return;
        final float dt=Math.min(elapsedSeconds,1f/30), elapsed=Math.max(elapsedSeconds,.001f);
        animationTime += dt;
        // Common period of the contour's .81/1.17/1.53 rad/s waves.
        if(animationTime>TAU/.09f)animationTime-=TAU/.09f;
        if(!spinning && heldIndex<0) {
            if(hasSpinTarget){spinVelocity+=(90*(spinTarget-spin)-13*spinVelocity)*dt;spin+=spinVelocity*dt;
                if(Math.abs(spin-spinTarget)<.002f && Math.abs(spinVelocity)<.015f){spin=wrap(spinTarget);hasSpinTarget=false;spinVelocity=0;}}
            else if(Math.abs(spinVelocity)>.01f){float decay=decay(dt,SPIN_DECAY);spin=wrap(spin+spinVelocity*SPIN_DECAY*(1-decay));spinVelocity*=decay;if(Math.abs(spinVelocity)<=.01f)spinVelocity=0;}
        }
        final float orbitDecay=decay(dt,ORBIT_DECAY), smooth=1-decay(dt,.05f);
        for(Body b:bodies){
            b.phase=wrap(b.phase+CRUISE*dt);
            if(!b.held){
                b.angularOffset=clamp(b.angularOffset+b.angularVelocity*ORBIT_DECAY*(1-orbitDecay),-TAU,TAU);b.angularVelocity*=orbitDecay;
                if(Math.abs(b.angularVelocity)<.01f)b.angularVelocity=0;
                if(!b.returning&&Math.abs(b.angularVelocity)<.12f)b.angularOffset*=decay(dt,.6f);
                if(b.returning){
                    b.vx+=(-90*b.offsetX-9*b.vx)*dt;b.vy+=(-90*b.offsetY-9*b.vy)*dt;
                    b.offsetX+=b.vx*dt;b.offsetY+=b.vy*dt;
                    b.stretchX+=(1-b.stretchX)*Math.min(1,dt*8);b.stretchY+=(1-b.stretchY)*Math.min(1,dt*8);
                    if(Math.hypot(b.offsetX,b.offsetY)<.8&&Math.hypot(b.vx,b.vy)<8&&Math.abs(b.scale-1)<.015&&Math.abs(b.scaleV)<.1){
                        b.offsetX=b.offsetY=b.vx=b.vy=0;b.returning=b.launched=false;b.stretchX=b.stretchY=1;
                    }
                }
            }
            b.scaleV+=(200*((b.held?1.38f:1)-b.scale)-15*b.scaleV)*dt;b.scale+=b.scaleV*dt;
            refresh(b);
            Pose p=b.pose;
            float rawX=clamp((p.x-b.lastX)/elapsed,-1500,1500),rawY=clamp((p.y-b.lastY)/elapsed,-1500,1500);
            b.liquidVX+=(rawX-b.liquidVX)*smooth;b.liquidVY+=(rawY-b.liquidVY)*smooth;
            b.lastX=p.x;b.lastY=p.y;
            float targetX=-b.liquidVX*.03f,targetY=-b.liquidVY*.03f;
            if(b.held){float dx=p.homeX-p.x,dy=p.homeY-p.y,d=(float)Math.hypot(dx,dy),t=Math.min(d/220,1)*p.size*.2f;
                if(d>.01f){targetX+=dx/d*t;targetY+=dy/d*t;}}
            float m=(float)Math.hypot(targetX,targetY),limit=p.size*.4f;
            if(m>limit){targetX*=limit/m;targetY*=limit/m;}
            b.pullVX+=(170*(targetX-b.pullX)-9*b.pullVX)*dt;b.pullVY+=(170*(targetY-b.pullY)-9*b.pullVY)*dt;
            b.pullX+=b.pullVX*dt;b.pullY+=b.pullVY*dt;
        }
        collide(dt); refreshAll();
    }

    private void collide(float dt){
        for(Body b:bodies)b.dentTargetX=b.dentTargetY=0;
        for(int i=0;i<bodies.length;i++)for(int j=i+1;j<bodies.length;j++){
            Body a=bodies[i],b=bodies[j];if((!a.launched&&!b.launched)||a.held||b.held)continue;
            Pose A=a.pose,B=b.pose;
            float ra=A.size*A.zoom*.5f,rb=B.size*B.zoom*.5f,gap=ra+rb+4;
            float depth=1-Math.min(Math.abs(A.depth-B.depth)*rx/(gap*1.5f),1);
            if(depth<=0)continue;
            float dx=B.x-A.x,dy=B.y-A.y,d=(float)Math.hypot(dx,dy);
            if(d<.01f){dx=.01f;dy=0;d=.01f;}float overlap=gap-d;if(overlap<=0)continue;
            float nx=dx/d,ny=dy/d,closing=(b.vx-a.vx)*nx+(b.vy-a.vy)*ny,force=(260*overlap-40*Math.min(closing,0))*depth;
            pushBody(a,-nx*force*.5f,-ny*force*.5f,dt);pushBody(b,nx*force*.5f,ny*force*.5f,dt);
            float dent=Math.min(overlap/Math.max(1,Math.min(ra,rb)),.3f);
            a.dentTargetX+=nx*dent;a.dentTargetY+=ny*dent;b.dentTargetX-=nx*dent;b.dentTargetY-=ny*dent;
        }
        float smooth=1-decay(dt,.08f);
        for(Body b:bodies){b.dentX+=(b.dentTargetX-b.dentX)*smooth;b.dentY+=(b.dentTargetY-b.dentY)*smooth;}
    }
    private void pushBody(Body b,float fx,float fy,float dt){
        Pose p=b.pose;float l=Math.max(1,(float)Math.hypot(p.tx,p.ty)),tx=p.tx/l,ty=p.ty/l,along=fx*tx+fy*ty;
        b.angularVelocity=clamp(CRUISE+b.angularVelocity+along/l*.5f*dt,-MAX_SPIN,MAX_SPIN)-CRUISE;
        b.vx+=(fx-tx*along*.5f)*dt;b.vy+=(fy-ty*along*.5f)*dt;capVelocity(b);b.returning=true;
    }
    private static void capVelocity(Body b){float speed=(float)Math.hypot(b.vx,b.vy);if(speed>1500){b.vx*=1500/speed;b.vy*=1500/speed;}}
    private float angularDisplacement(Body b){float cap=.32f*TAU/bodies.length;return cap*(float)Math.tanh(b.angularOffset/cap);}
    private float angle(Body b){return wrap(b.held?b.heldAngle:b.phase+spin+angularDisplacement(b));}
    private void clearBody(Body b, boolean freezeAngle){
        // Reduced motion freezes the temporary angular displacement as-is. On
        // resumption it decays naturally; lifecycle retirement discards it.
        // Folding it into phase would collapse the evenly spaced permanent slots.
        if(!freezeAngle)b.angularOffset=0;
        b.angularVelocity=b.offsetX=b.offsetY=b.vx=b.vy=0;
        b.pullX=b.pullY=b.pullVX=b.pullVY=b.liquidVX=b.liquidVY=b.scaleV=0;b.scale=b.stretchX=b.stretchY=1;
        b.returning=b.launched=false;b.dentX=b.dentY=b.dentTargetX=b.dentTargetY=0;
    }
    private void refreshAll(){for(Body b:bodies)refresh(b);}
    private void refresh(Body b){
        Pose p=b.pose;
        p.angle=angle(b);float c=(float)Math.cos(p.angle),s=(float)Math.sin(p.angle);
        p.homeX=cx+rx*c*ROLL_COS-ry*s*ROLL_SIN;p.homeY=cy+rx*c*ROLL_SIN+ry*s*ROLL_COS;
        p.tx=-rx*s*ROLL_COS-ry*c*ROLL_SIN;p.ty=-rx*s*ROLL_SIN+ry*c*ROLL_COS;p.depth=s*DEPTH_COS;
        p.x=b.held?b.dragX:p.homeX+b.offsetX;p.y=b.held?b.dragY:p.homeY+b.offsetY;
        p.held=b.held;p.returning=b.returning;p.size=diameter*(1+.32f*p.depth);
        p.modelZoom=Math.max(.2f,b.scale)*(p.index==selected?1.10f:1);
        float radius=p.size*.5f*p.modelZoom;
        // Cheap conservative check: maximum harmonic + dent radius is 1.15,
        // linear tangent stretch plus liquid bias/quadratic pull. Only near
        // an edge do we sample the actual membrane (including outline).
        float pull=Math.min(.8f,(float)Math.hypot(b.pullX,b.pullY)/Math.max(1f,p.size*.5f));
        float norm=1.15f*(1f+.7f*pull)+.45f*pull+.12f*pull*1.15f*1.15f;
        float extent=radius*norm*Math.max(b.stretchX,b.stretchY)*1.10f+Envelope.STROKE_PAD_DP;
        if (p.x-extent < 0f || p.x+extent > width || p.y-extent < top || p.y+extent > bottom) {
            contour(p.index,.10f,fitContour);
            fitEnvelope.set(fitContour);
            float feasible=fitEnvelope.fitRadius(radius,0f,top,width,bottom);
            // Near the viewport edge compress before clamping the center.
            // Keep most of the visible membrane and as much finger travel
            // as possible: a full-size center clamp can erase a valid pull.
            float minimum=feasible*(b.held||b.returning?.60f:.86f);
            radius=Math.max(minimum,fitEnvelope.radiusAtCenter(feasible,p.x,p.y,0f,top,width,bottom));
            // Fit the displayed model itself, so draw, hit, collisions and
            // liquid velocity all observe one center/radius. The raw pointer
            // displacement remains owned by the gesture, not this fitting.
            p.x=fitEnvelope.fitX(p.x,radius,0f,width);
            p.y=fitEnvelope.fitY(p.y,radius,top,bottom);
        }
        p.zoom=radius/Math.max(.001f,p.size*.5f);
    }
    /** Sample the deformed membrane (49 point pairs, first and last close the path). */
    public void contour(int i,float extra,float[] xy){
        if(xy==null||xy.length<CONTOUR_POINTS*2)throw new IllegalArgumentException("contour buffer");
        Body b=bodies[i];Pose p=b.pose;
        float radius=Math.max(1,p.size*.5f),len=(float)Math.hypot(b.pullX,b.pullY),pull=clamp(len/radius,0,.8f);
        float wx=len>.001f?b.pullX/len:1,wy=len>.001f?b.pullY/len:0;
        float along=1+.7f*pull,across=1+.3f*pull,wobble=reduced?0:1,time=animationTime*.9f;
        float dentLen=(float)Math.hypot(b.dentX,b.dentY),dent=Math.min(.3f,dentLen),dx=dentLen>.001?b.dentX/dentLen:0,dy=dentLen>.001?b.dentY/dentLen:0;
        float scale=1+(finite(extra)?clamp(extra,-.25f,.5f):0);
        prepareContourBase(time,wobble);
        for(int j=0;j<SEGMENTS;j++){
            float ca=COS[0][j],sa=SIN[0][j];
            float r=contourBase[j];
            float t=clamp((ca*dx+sa*dy-.2f)/.8f,0,1),bump=t*t*(3-2*t);r+=dent*(.20f-1.4f*bump);
            float ux=ca*r,uy=sa*r,u=ux*wx+uy*wy,v=-ux*wy+uy*wx;
            float su=u*along+.45f*pull+.12f*pull*u*u,sv=v/across;
            xy[j*2]=scale*(su*wx-sv*wy)*b.stretchX;xy[j*2+1]=scale*(su*wy+sv*wx)*b.stretchY;
        }
        xy[96]=xy[0];xy[97]=xy[1];
    }
    // Memoize only the common per-time wobble before each body's dent/pull.
    private void prepareContourBase(float time,float wobble){
        int bits=Float.floatToRawIntBits(time);
        if(contourBaseReady&&contourTimeBits==bits&&contourReduced==reduced)return;
        float s2=(float)Math.sin(time*.9), c2=(float)Math.cos(time*.9);
        float s3=(float)Math.sin(-time*1.3+1), c3=(float)Math.cos(-time*1.3+1);
        float s4=(float)Math.sin(time*1.7+2), c4=(float)Math.cos(time*1.7+2);
        for(int j=0;j<SEGMENTS;j++){
            float r=1+wobble*(.05f*(SIN[1][j]*c2+COS[1][j]*s2)+.032f*(SIN[2][j]*c3+COS[2][j]*s3)+.008f*(SIN[3][j]*c4+COS[3][j]*s4));
            contourBase[j]=r;
        }
        contourTimeBits=bits;contourReduced=reduced;contourBaseReady=true;
    }
    private void packContour(int i,float extra,float[] params,int at){
        Body b=bodies[i];Pose p=b.pose;
        float radius=Math.max(1,p.size*.5f),len=(float)Math.hypot(b.pullX,b.pullY),pull=clamp(len/radius,0,.8f);
        float wx=len>.001f?b.pullX/len:1,wy=len>.001f?b.pullY/len:0;
        float along=1+.7f*pull,across=1+.3f*pull;
        float dentLen=(float)Math.hypot(b.dentX,b.dentY),dent=Math.min(.3f,dentLen),dx=dentLen>.001?b.dentX/dentLen:0,dy=dentLen>.001?b.dentY/dentLen:0;
        float scale=1+(finite(extra)?clamp(extra,-.25f,.5f):0);
        params[at]=pull; params[at+1]=wx; params[at+2]=wy;
        params[at+3]=along; params[at+4]=across; params[at+5]=dent;
        params[at+6]=dx; params[at+7]=dy; params[at+8]=scale;
        params[at+9]=b.stretchX; params[at+10]=b.stretchY;
    }
    /** Render only: ordinary body contours and the renderer-selected outline.
     * Hit testing and motion state remain entirely Java. A missing or rejected
     * capability is retired for this model, rather than probed on every frame.
     */
    boolean batchContours(int outlineIndex,float[] xy){
        int n=bodies.length;
        if(nativeContourUnavailable||outlineIndex<0||outlineIndex>=n||xy==null||xy.length!=(n+1)*CONTOUR_POINTS*2)return false;
        if(batchParams==null)batchParams=new float[(n+1)*11];
        prepareContourBase(animationTime*.9f,reduced?0:1);
        for(int i=0;i<n;i++)packContour(i,0,batchParams,i*11);
        packContour(outlineIndex,.09f,batchParams,n*11);
        try {
            if(batchNative(COS[0],SIN[0],contourBase,batchParams,xy,n+1))return true;
        } catch(UnsatisfiedLinkError unavailable) {
            // Old builds/libraries lack this optional native entry point.
        }
        nativeContourUnavailable=true;
        return false;
    }
    static native boolean batchNative(float[] cos,float[] sin,float[] base,float[] params,float[] xy,int count);
    /** Integer painter order matching the prototype depth stack. Ties use stable index order. */
    public int drawOrder(int i){Pose p=bodies[i].pose;return 20+Math.round((p.depth+1)*50)+(p.held?200:p.returning?100:0);}
    /** Depth-sorted membrane hit; 44dp minimum target fallback, never an empty-track hit. */
    public int hit(float x,float y){
        if(!finite(x)||!finite(y))return -1;
        int best=-1,order=Integer.MIN_VALUE;
        for(int i=0;i<bodies.length;i++){
            Pose p=bodies[i].pose;float radius=p.size*p.zoom/2;
            if(radius<.001f)continue;
            float dx=x-p.x,dy=y-p.y;
            if(dx*dx+dy*dy>Math.max(22,radius*3.5f)*Math.max(22,radius*3.5f))continue;
            int z=drawOrder(i);
            if(z<order)continue;
            contour(i,0,hitContour);
            if(polygonContains(dx/radius,dy/radius,hitContour)||Math.hypot(dx,dy)<=22){
                best=i;order=z;
            }
        }
        return best;
    }
    private static boolean polygonContains(float x,float y,float[] xy){
        boolean inside=false;
        for(int i=0,j=47;i<48;j=i++){
            float ax=xy[i*2],ay=xy[i*2+1],bx=xy[j*2],by=xy[j*2+1];
            if((ay>y)!=(by>y)&&x<(bx-ax)*(y-ay)/(by-ay)+ax)inside=!inside;
        }
        return inside;
    }
    private static float soften(float v,float min,float max){return v<min?min-16*(float)Math.tanh((min-v)/16):v>max?max+16*(float)Math.tanh((v-max)/16):v;}
    private static float decay(float dt,float tau){return (float)Math.exp(-dt/tau);}
    private static float clamp(float x,float a,float b){return Math.max(a,Math.min(b,x));}
    private static int mod(int i,int n){return ((i%n)+n)%n;}
    private static float wrap(float a){return (float)Math.atan2(Math.sin(a),Math.cos(a));}
    private static boolean finite(float f){return !Float.isNaN(f)&&!Float.isInfinite(f);}
}
