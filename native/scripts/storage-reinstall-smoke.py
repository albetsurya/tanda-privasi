"""Synthetic-only end-to-end real SAF migration and reinstall on CI emulator."""
import hashlib, json, re, struct, subprocess, sys, time, xml.etree.ElementTree as ET, zlib
from pathlib import Path
APP = "web.id.askstudio.markvacy.nativepreview.full"
MAIN = APP + "/id.askstudio.markvacy.MainActivity"
FOLDER = "MarkvacySyntheticSmoke"
ROOT = "/sdcard/Documents/" + FOLDER
PASSWORD = "MkV12345"
KEY = "a"*32
PAGE = "files/markvacy-pages/"+KEY+".png"
ARTIFACTS = Path("storage-smoke")
ARTIFACTS.mkdir(exist_ok=True)
apk = sys.argv[1]
def adb(*args, data=None, check=True):
    return subprocess.run(["adb",*args], input=data, stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=check, timeout=150).stdout
def shell(*args, data=None): return adb("shell",*args,data=data).decode(errors="replace").strip()
def state():
    shell("uiautomator","dump","/sdcard/window.xml")
    xml = adb("exec-out","cat","/sdcard/window.xml")
    return ET.fromstring(xml)
def wait_node(predicate, label, seconds=70):
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        try:
            nodes=list(state().iter("node"))
            found=next((n for n in nodes if predicate(n.attrib)),None)
            if found is not None:return found.attrib
        except (ET.ParseError, subprocess.SubprocessError):pass
        time.sleep(.7)
    raise AssertionError("UI missing: "+label)
def match(text):
    return lambda a:a.get("text","").casefold()==text.casefold() or a.get("content-desc","").casefold()==text.casefold()
def see(text,seconds=70):return wait_node(match(text),text,seconds)
def tap_node(n):
    x1,y1,x2,y2=map(int,re.findall(r"\d+",n["bounds"]));shell("input","tap",str((x1+x2)//2),str((y1+y2)//2));time.sleep(.4)
def swipe_up():
    size=shell("wm","size")
    w,h=map(int,re.findall(r"(\d+)x(\d+)",size)[-1])
    shell("input","swipe",str(w//2),str(int(h*.80)),str(w//2),str(int(h*.28)),"350")
def tap(text):
    try: node=see(text,8)
    except AssertionError:
        swipe_up();node=see(text,20)
    tap_node(node)
def screenshot(name): (ARTIFACTS/(name+".png")).write_bytes(adb("exec-out","screencap","-p"))
def edit_nodes():
    return [n.attrib for n in state().iter("node") if n.attrib.get("class")=="android.widget.EditText"]
def choose(parent=False,auto=False):
    tap("Pilih folder")
    try: node=see(FOLDER,12)
    except AssertionError:
        # The picker may start at the volume root on first run.
        tap("Documents");node=see(FOLDER)
    if not parent:tap_node(node)
    b=wait_node(lambda a:match("Use this folder")(a) or a.get("resource-id","").endswith(":id/action_menu_select"),"Use this folder")
    tap_node(b)
    tap_node(wait_node(lambda a:match("Allow")(a) or a.get("resource-id","")=="android:id/button1","Allow folder"))
    if not auto:see("Markvacy" if parent else FOLDER)
def enter(new):
    count=2 if new else 1
    for i in range(count):
        end=time.monotonic()+30
        while time.monotonic()<end:
            nodes=edit_nodes()
            if len(nodes)>i:break
            swipe_up();time.sleep(.5)
        else: raise AssertionError("Password field not visible")
        tap_node(nodes[i]);shell("input","text",PASSWORD)
        if "mInputShown=true" in shell("dumpsys","input_method"):
            shell("input","keyevent","4") # hide IME before next field
    tap("Simpan & buka koleksi" if new else "Buka koleksi")
    see("Dokumen Saya",100);see("Arsip sintetis",60);see("Folder kosong",60)
def png():
    def chunk(t,b):return struct.pack(">I",len(b))+t+b+struct.pack(">I",zlib.crc32(t+b)&0xffffffff)
    return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",1,1,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(b"\x00\x11\x22\x33"))+chunk(b"IEND",b"")
def private_write(path, data):
    adb("shell","run-as",APP,"mkdir","-p",str(Path(path).parent))
    adb("shell","run-as",APP,"sh","-c",f"'cat > {path}'",data=data)
def private_read(path):return adb("exec-out","run-as",APP,"cat",path)
def verify_page():assert hashlib.sha256(private_read(PAGE)).digest()==hashlib.sha256(png()).digest()
print(adb("install","-r",apk).decode())
shell("mkdir","-p",ROOT)
legacy={"schema":1,"nextId":4,"folders":[{"id":1,"name":"Arsip sintetis","tone":0,"documents":[{"id":2,"name":"Dokumen uji","pages":1,"assets":[{"key":KEY,"width":1,"height":1}]}]},{"id":3,"name":"Folder kosong","tone":2}]}
prefs=ET.Element("map");ET.SubElement(prefs,"string",name="workspace_v1").text=json.dumps(legacy)
private_write("shared_prefs/markvacy_native_preview.xml",ET.tostring(prefs,encoding="utf-8",xml_declaration=True))
private_write(PAGE,png())
verify_page()
shell("am","start","-n",MAIN);see("Penyimpanan permanen")
choose();enter(True);verify_page();screenshot("01-migrated")
# Remembered key must survive process death, not app uninstall.
shell("am","force-stop",APP);shell("am","start","-n",MAIN)
see("Dokumen Saya",100);verify_page();screenshot("01b-remembered")
files=shell("ls","-1",ROOT).splitlines()
assert "markvacy-vault.key" in files
assert sum(f.startswith("object-") for f in files)==1
assert sum(f.startswith("index-") for f in files)==1
before={f:hashlib.sha256(adb("exec-out","cat",ROOT+"/"+f)).hexdigest() for f in files}
assert not any(b"Arsip sintetis" in adb("exec-out","cat",ROOT+"/"+f) for f in files)
assert not any(png() in adb("exec-out","cat",ROOT+"/"+f) for f in files)
print("Migration verified; actually uninstalling synthetic app.")
print(adb("uninstall",APP).decode())
assert {f:hashlib.sha256(adb("exec-out","cat",ROOT+"/"+f)).hexdigest() for f in files}==before
print(adb("install",apk).decode())
shell("am","start","-n",MAIN);see("Penyimpanan permanen")
choose();enter(False);verify_page();screenshot("02-reinstalled")
assert {f:hashlib.sha256(adb("exec-out","cat",ROOT+"/"+f)).hexdigest() for f in files}==before
(ARTIFACTS/"result.json").write_text(json.dumps({"migrated":True,"uninstalled":True,"reinstalled":True,"pageSha256":hashlib.sha256(png()).hexdigest(),"sharedFiles":before,"emptyFolderSurvives":True},indent=2))
print("PASS protected SAF migration, remember device, uninstall/reinstall, exact page recovery.")
# Independent passwordless migration: choose Documents itself and let app create Markvacy.
shell("am","force-stop",APP);adb("uninstall",APP);adb("install",apk)
private_write("shared_prefs/markvacy_native_preview.xml",ET.tostring(prefs,encoding="utf-8",xml_declaration=True))
private_write(PAGE,png())
shell("am","start","-n",MAIN);see("Penyimpanan permanen")
choose(parent=True);tap("Tanpa kata sandi");tap("Simpan & buka koleksi")
see("Dokumen Saya",100);see("Folder kosong",60);verify_page();screenshot("03-open-mode")
open_root="/sdcard/Documents/Markvacy"
open_files=shell("ls","-1",open_root).splitlines()
assert "markvacy-vault.key" in open_files
assert adb("exec-out","cat",open_root+"/markvacy-vault.key").startswith(b"MKVOPEN1")
open_before={f:hashlib.sha256(adb("exec-out","cat",open_root+"/"+f)).hexdigest() for f in open_files}
shell("am","force-stop",APP);shell("am","start","-n",MAIN);see("Dokumen Saya",100);verify_page()
adb("uninstall",APP)
assert {f:hashlib.sha256(adb("exec-out","cat",open_root+"/"+f)).hexdigest() for f in open_files}==open_before
adb("install",apk);shell("am","start","-n",MAIN);see("Penyimpanan permanen")
choose(parent=True,auto=True);see("Dokumen Saya",100);see("Folder kosong",60);verify_page()
assert {f:hashlib.sha256(adb("exec-out","cat",open_root+"/"+f)).hexdigest() for f in open_files}==open_before
screenshot("04-open-reinstalled")
result=json.loads((ARTIFACTS/"result.json").read_text())
result.update({"rememberedDevice":True,"passwordLength":8,"passwordlessReinstalled":True,"automaticFolder":True,"passwordlessSharedFiles":open_before})
(ARTIFACTS/"result.json").write_text(json.dumps(result,indent=2))
print("PASS automatic Documents/Markvacy creation, passwordless migration, uninstall/reinstall and exact page recovery.")
