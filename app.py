"""ATLASWAY trip budget API (FastAPI, in-memory). Run: uvicorn app:app --reload"""
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

app = FastAPI(title="ATLASWAY API")
app.add_middleware(CORSMiddleware, allow_origins=["*"], allow_methods=["*"], allow_headers=["*"])
EXPENSES: list[dict] = []


class Expense(BaseModel):
    title: str
    amount: float = Field(gt=0)
    payer: str
    owed: dict[str, float]  # per-person share; must sum to amount


def settle(expenses):
    """Greedy debt minimization: at most N-1 transfers. Works in integer cents."""
    bal = {}
    for e in expenses:
        bal[e["payer"]] = bal.get(e["payer"], 0) + round(e["amount"] * 100)
        for p, v in e["owed"].items():
            bal[p] = bal.get(p, 0) - round(v * 100)
    cr = [[p, v] for p, v in bal.items() if v > 0]
    de = [[p, -v] for p, v in bal.items() if v < 0]
    out = []
    while cr and de:
        cr.sort(key=lambda x: -x[1])
        de.sort(key=lambda x: -x[1])
        m = min(cr[0][1], de[0][1])
        out.append({"from": de[0][0], "to": cr[0][0], "amount": m / 100})
        cr[0][1] -= m
        de[0][1] -= m
        cr = [x for x in cr if x[1]]
        de = [x for x in de if x[1]]
    return out


@app.get("/health")
def health():
    return {"status": "ok", "expenses": len(EXPENSES)}


@app.post("/expenses")
def add_expense(e: Expense):
    if abs(sum(e.owed.values()) - e.amount) > 0.01:
        raise HTTPException(422, "Shares must sum to the amount")
    EXPENSES.append(e.model_dump())
    return {"count": len(EXPENSES)}


@app.get("/expenses")
def list_expenses():
    return EXPENSES


@app.delete("/expenses")
def clear_expenses():
    EXPENSES.clear()
    return {"count": 0}


@app.get("/settlements")
def settlements():
    return settle(EXPENSES)
