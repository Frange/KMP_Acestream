from PIL import Image, ImageDraw
S=2048
def lerp(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
def art(full=True, size=S):
    """full: includes rounded-square background. Otherwise transparent foreground only (for Android adaptive)."""
    im=Image.new("RGBA",(S,S),(0,0,0,0))
    if full:
        bg=Image.new("RGBA",(S,S))
        px=bg.load()
        top,bot=(30,42,78),(10,13,22)
        for y in range(S):
            c=lerp(top,bot,y/S)
            for x in range(S): px[x,y]=c+(255,)
        m=Image.new("L",(S,S),0); ImageDraw.Draw(m).rounded_rectangle((100,100,S-100,S-100),radius=420,fill=255)
        im.paste(bg,(0,0),m)
    d=ImageDraw.Draw(im)
    k=1.3 if full else 1.0
    cx=S/2; h=250*k; gap=26*k
    widths=[1040*k,720*k,400*k]
    cols=[(70,130,245),(104,160,255),(158,196,255)]
    total=3*h+2*gap
    y=S/2+total/2   # bottom of lowest tier
    ys=[]
    for w,c in zip(widths,cols):
        d.rounded_rectangle((cx-w/2,y-h,cx+w/2,y),radius=34*k,fill=c+(255,))
        ys.append((y-h,y)); y=y-h-gap
    # play triangle centred on the middle tier... bold, dark
    my=(ys[1][0]+ys[1][1])/2
    r=h*0.38
    d.polygon([(cx-r*0.75,my-r),(cx-r*0.75,my+r),(cx+r*0.95,my)],fill=(12,16,28,255))
    return im
def save(im,size,path): im.resize((size,size),Image.LANCZOS).save(path)
if __name__=="__main__":
    import os,sys
    out=sys.argv[1]
    full=art(True)
    full.save(out+"/preview.png")

def build(root):
    import os, subprocess, shutil
    full=art(True); fg=art(False)
    res=root+"/composeApp/src/desktopMain/resources-icon"
    os.makedirs(res,exist_ok=True)
    full.resize((512,512),Image.LANCZOS).save(res+"/icon.png")
    # macOS icns
    iset="/tmp/icon/zigurat.iconset"; shutil.rmtree(iset,ignore_errors=True); os.makedirs(iset)
    for sz in (16,32,128,256,512):
        save(full,sz,f"{iset}/icon_{sz}x{sz}.png"); save(full,sz*2,f"{iset}/icon_{sz}x{sz}@2x.png")
    subprocess.check_call(["iconutil","-c","icns",iset,"-o",res+"/icon.icns"])
    # Windows ico
    full.resize((256,256),Image.LANCZOS).save(res+"/icon.ico",sizes=[(16,16),(24,24),(32,32),(48,48),(64,64),(128,128),(256,256)])
    # Android
    a=root+"/composeApp/src/androidMain/res"
    for d,sz in (("mdpi",48),("hdpi",72),("xhdpi",96),("xxhdpi",144),("xxxhdpi",192)):
        save(full,sz,f"{a}/mipmap-{d}/ic_launcher.png"); save(full,sz,f"{a}/mipmap-{d}/ic_launcher_round.png")
    os.makedirs(a+"/drawable-nodpi",exist_ok=True)
    save(fg,432,a+"/drawable-nodpi/ic_launcher_fg.png")
if __name__=="__main__" and len(sys.argv)>2: build(sys.argv[2])
