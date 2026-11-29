# pip install fastapi uvicorn sqlalchemy pydantic ; run: uvicorn main:app --reload
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from sqlalchemy import create_engine, Column, Integer, Float, String, JSON
from sqlalchemy.orm import declarative_base, sessionmaker

engine = create_engine("sqlite:///voyage.db", connect_args={"check_same_thread": False})
Session = sessionmaker(bind=engine); Base = declarative_base()

class ExpenseDB(Base):
    __tablename__ = "expenses"
    id = Column(Integer, primary_key=True); title = Column(String); amount = Column(Float)
    category = Column(String); payer = Column(String); date = Column(String)
    location = Column(String); lat = Column(Float); lng = Column(Float); owed = Column(JSON)

class SpotDB(Base):
    __tablename__ = "spots"
    id = Column(Integer, primary_key=True); name = Column(String); category = Column(String)
    price = Column(Integer); lat = Column(Float); lng = Column(Float); tip = Column(String)
    rating_sum = Column(Float, default=0); rating_count = Column(Integer, default=0); tags = Column(JSON, default={})
Base.metadata.create_all(engine)

class ExpenseIn(BaseModel):
    title: str; amount: float = Field(gt=0); category: str; payer: str; date: str
    location: str = ""; lat: float | None = None; lng: float | None = None
    owed: dict[str, float]  # per-person share, computed by the split mode on the client
class SpotIn(BaseModel):
    name: str; category: str; price: int = Field(ge=1, le=4); lat: float; lng: float; tip: str = ""
class ReviewIn(BaseModel):
    stars: int = Field(ge=1, le=5); text: str = ""; tags: list[str] = []

def dynamic_score(total, n, C=4.2, m=2.0):
    R = total / n if n else 0
    return (R * n + C * m) / (n + m)

def settle(balances: dict[str, float]):
    cr = sorted([[p, v] for p, v in balances.items() if v > 0.004], key=lambda x: -x[1])
    de = sorted([[p, -v] for p, v in balances.items() if v < -0.004], key=lambda x: -x[1])
    out = []
    while cr and de:
        cr.sort(key=lambda x: -x[1]); de.sort(key=lambda x: -x[1])
        a = round(min(cr[0][1], de[0][1]), 2)
        out.append({"from": de[0][0], "to": cr[0][0], "amount": a})
        cr[0][1] = round(cr[0][1] - a, 2); de[0][1] = round(de[0][1] - a, 2)
        cr = [x for x in cr if x[1] > 0.004]; de = [x for x in de if x[1] > 0.004]
    return out

app = FastAPI(title="VoyageSplit API")
app.add_middleware(CORSMiddleware, allow_origins=["*"], allow_methods=["*"], allow_headers=["*"])

@app.post("/expenses")
def add_expense(e: ExpenseIn):
    if abs(sum(e.owed.values()) - e.amount) > 0.01: raise HTTPException(422, "Shares must sum to amount")
    with Session() as s:
        row = ExpenseDB(title=e.title, amount=e.amount, category=e.category, payer=e.payer, date=e.date,
                        location=e.location, lat=e.lat, lng=e.lng, owed=e.owed)
        s.add(row); s.commit(); return {"id": row.id}
@app.get("/expenses")
def list_expenses():
    with Session() as s:
        return [{c.name: getattr(r, c.name) for c in ExpenseDB.__table__.columns} for r in s.query(ExpenseDB)]
@app.get("/settlements")
def settlements():
    bal: dict[str, float] = {}
    with Session() as s:
        for r in s.query(ExpenseDB):
            bal[r.payer] = bal.get(r.payer, 0) + r.amount
            for p, v in r.owed.items(): bal[p] = bal.get(p, 0) - v
    return settle(bal)
@app.post("/spots")
def add_spot(p: SpotIn):
    with Session() as s:
        row = SpotDB(**p.model_dump(), tags={}); s.add(row); s.commit(); return {"id": row.id}
@app.get("/spots")
def spots(category: str | None = None):
    with Session() as s:
        q = s.query(SpotDB); q = q.filter_by(category=category) if category else q
        out = [{"id": r.id, "name": r.name, "category": r.category, "price": r.price, "lat": r.lat, "lng": r.lng,
                "tip": r.tip, "reviews": r.rating_count, "tags": r.tags,
                "score": round(dynamic_score(r.rating_sum, r.rating_count), 4)} for r in q]
    return sorted(out, key=lambda x: -x["score"])  # re-ranked on every request
@app.post("/spots/{sid}/reviews")
def review(sid: int, r: ReviewIn):
    with Session() as s:
        row = s.get(SpotDB, sid)
        if not row: raise HTTPException(404)
        row.rating_sum += r.stars; row.rating_count += 1
        t = dict(row.tags or {}); [t.__setitem__(x, t.get(x, 0) + 1) for x in r.tags]; row.tags = t
        s.commit(); return {"score": dynamic_score(row.rating_sum, row.rating_count)}
