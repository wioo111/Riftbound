"""Original waystation city wing: an optional rear desk behind existing shelves."""
import json

RID = "library_reading_nook"
DESK = (6,1,9)
SHELVES = {(6,1,7),(6,2,7),(6,1,8),(6,2,8)}
PAGES = (
    "归路 1｜轻走\n沿白黄羊毛走，远离裸石旁的幽匿感测体。\n\nReturn 1: follow the wool to muffle footsteps.",
    "归路 2｜找井\n不必修铁门。循铜饰和嵌灯绕回羊毛井梯。\n\nReturn 2: follow copper and lamps back to the ladder. The iron door is optional.",
)
WEIGHTS = (("library",2),("tomb",3),("lower_court_cache",3),(RID,1))

def append_reading_nook(w, T, I, B, L, C):
    def add(p, name, props=None, nbt=None):
        if w.blocks.get(p) != ("air",(),None):
            raise ValueError(f"Reading nook would replace an authored non-air block at {p}")
        w.put(*p,name,props,nbt)
    for p in sorted(SHELVES):add(p,"bookshelf")
    book={"id":T("minecraft:written_book"),"Count":B(1),"tag":C({
        "title":T("返程笔记 / Return Notes"),
        "author":T("The Waystation Archive"),
        "generation":I(0),"resolved":B(1),
        "pages":L(8,[json.dumps({"text":text},ensure_ascii=False,separators=(",",":")) for text in PAGES]),
    })}
    add(DESK,"lectern",{"facing":"west","has_book":"true","powered":"false"}, {"id":T("minecraft:lectern"),"Book":C(book),"Page":I(0)})
