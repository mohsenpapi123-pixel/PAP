import json
from pathlib import Path
import pandas as pd
import numpy as np

ROOT = Path("data")
BID = next((ROOT / "bid").glob("*.csv"))
ASK = next((ROOT / "ask").glob("*.csv"))
OUT = Path("results")
OUT.mkdir(exist_ok=True)

def load(path, side):
    df = pd.read_csv(path)
    required = {"timestamp", "open", "high", "low", "close"}
    if not required.issubset(df.columns):
        raise ValueError(f"{path}: missing columns {required - set(df.columns)}")
    df["time"] = pd.to_datetime(df["timestamp"], unit="ms", utc=True).dt.tz_convert("America/New_York")
    df = df.set_index("time")[["open", "high", "low", "close"]].astype(float)
    return df[~df.index.duplicated(keep="last")].sort_index().add_prefix(side + "_")

bid, ask = load(BID, "b"), load(ASK, "a")
x = bid.join(ask, how="inner").sort_index()
x = x.loc[(x.index >= pd.Timestamp("2020-01-01", tz="America/New_York")) & (x.index < pd.Timestamp("2026-01-01", tz="America/New_York"))]
for c in ["open", "high", "low", "close"]:
    x["m_" + c] = (x["b_" + c] + x["a_" + c]) / 2

# Session signal: 11:30-12:00 New York time; entry at 15:30, flatten by 16:00.
x["date"] = x.index.date
x["minute"] = x.index.hour * 60 + x.index.minute
signals = []
for day, g in x.groupby("date", sort=True):
    s = g[(g.minute >= 690) & (g.minute < 720)]  # 11:30-11:59
    e = g[g.minute == 930]                       # 15:30
    if len(s) != 30 or len(e) != 1:
        continue
    ret = s["m_close"].iloc[-1] - s["m_open"].iloc[0]
    rng = s["m_high"].max() - s["m_low"].min()
    signals.append({"date": pd.Timestamp(str(day)), "direction": int(np.sign(ret)),
                    "signal_move": float(ret), "signal_range": float(rng),
                    "entry_time": e.index[0]})
sig = pd.DataFrame(signals)
if sig.empty:
    raise RuntimeError("No complete sessions found; inspect data coverage.")
# Volatility threshold uses only prior sessions (expanding history, at least 20 observations).
sig["vol_median_prior"] = sig["signal_range"].shift(1).rolling(60, min_periods=20).median()

# H1 trend uses only fully completed hourly bars; a 14:00-labelled bar covers 14:00-15:00.
mid = x[["m_open", "m_high", "m_low", "m_close"]].resample("1h", label="left", closed="left").agg(
    {"m_open":"first","m_high":"max","m_low":"min","m_close":"last"}).dropna()
mid["ema50"] = mid.m_close.ewm(span=50, adjust=False, min_periods=50).mean()
mid["ema200"] = mid.m_close.ewm(span=200, adjust=False, min_periods=200).mean()
trend_rows = []
for _, row in sig.iterrows():
    # At 15:30 the last fully closed H1 candle is 14:00-15:00.
    eligible = mid.loc[mid.index <= (row.entry_time.floor("h") - pd.Timedelta(hours=1))]
    if eligible.empty:
        trend_rows.append(0)
    else:
        z = eligible.iloc[-1]
        trend_rows.append(1 if z.ema50 > z.ema200 and z.m_close > z.ema50 else (-1 if z.ema50 < z.ema200 and z.m_close < z.ema50 else 0))
sig["trend"] = trend_rows

# Conservative execution: long enters ask and exits bid; short enters bid and exits ask.
# Stop-first if both barriers occur in one M1 bar; fixed $10 price move = $10 gross at 0.01 lot
# under the stated 100 oz/lot contract assumption. Add $0.10 adverse slippage per side.
SLIP = 0.10
def simulate(row, direction, tag):
    if direction == 0:
        return None
    t = row.entry_time
    entrybar = x.loc[x.index == t]
    if len(entrybar) != 1:
        return None
    entry = float(entrybar["a_open"].iloc[0] if direction > 0 else entrybar["b_open"].iloc[0])
    entry += SLIP if direction > 0 else -SLIP
    end = t + pd.Timedelta(minutes=30)
    path = x.loc[(x.index >= t) & (x.index < end)]
    if len(path) < 30:
        return None
    exit_price, reason, exit_time = None, "TIME", path.index[-1]
    for ts, bar in path.iterrows():
        if direction > 0:
            stop_hit = bar.b_low <= entry - 10
            target_hit = bar.b_high >= entry + 10
            if stop_hit:
                exit_price, reason, exit_time = min(float(bar.b_open), entry - 10) - SLIP, "SL", ts
                break
            if target_hit:
                exit_price, reason, exit_time = entry + 10 - SLIP, "TP", ts
                break
        else:
            stop_hit = bar.a_high >= entry + 10
            target_hit = bar.a_low <= entry - 10
            if stop_hit:
                exit_price, reason, exit_time = max(float(bar.a_open), entry + 10) + SLIP, "SL", ts
                break
            if target_hit:
                exit_price, reason, exit_time = entry - 10 + SLIP, "TP", ts
                break
    if exit_price is None:
        last = path.iloc[-1]
        exit_price = (float(last.b_close) - SLIP) if direction > 0 else (float(last.a_close) + SLIP)
    pnl = (exit_price - entry) * direction  # $1 per $1 move at 0.01 lot under contract assumption
    return {"date": str(row.date.date()), "strategy": tag, "side": "BUY" if direction > 0 else "SELL",
            "signal_move": row.signal_move, "signal_range": row.signal_range, "trend": int(row.trend),
            "entry_time": str(t), "entry": entry, "exit_time": str(exit_time), "exit": exit_price,
            "exit_reason": reason, "pnl_usd_assumed": pnl}

variants = {
    "A_momentum_all_days": lambda r: r.direction,
    "B_momentum_high_vol": lambda r: r.direction if pd.notna(r.vol_median_prior) and r.signal_range > r.vol_median_prior else 0,
    "C_momentum_trend_aligned": lambda r: r.direction if r.trend == r.direction else 0,
    "D_momentum_high_vol_trend": lambda r: r.direction if pd.notna(r.vol_median_prior) and r.signal_range > r.vol_median_prior and r.trend == r.direction else 0,
}
trades = []
for _, r in sig.iterrows():
    for name, rule in variants.items():
        d = int(rule(r))
        if d:
            result = simulate(r, d, name)
            if result:
                trades.append(result)
td = pd.DataFrame(trades)
if td.empty:
    raise RuntimeError("No simulated trades.")
td.to_csv(OUT / "trades.csv", index=False)
summaries = []
for name, g in td.groupby("strategy"):
    wins = int((g.pnl_usd_assumed > 0).sum())
    losses = int((g.pnl_usd_assumed < 0).sum())
    net = float(g.pnl_usd_assumed.sum())
    gross_win = float(g.loc[g.pnl_usd_assumed > 0, "pnl_usd_assumed"].sum())
    gross_loss = float(-g.loc[g.pnl_usd_assumed < 0, "pnl_usd_assumed"].sum())
    eq = g.pnl_usd_assumed.cumsum()
    dd = float((eq - eq.cummax().clip(lower=0)).min())
    summaries.append({"strategy":name,"trades":len(g),"wins":wins,"losses":losses,
                      "win_rate_pct":round(100*wins/len(g),2),"net_pnl_assumed_usd":round(net,2),
                      "profit_factor":round(gross_win/gross_loss,4) if gross_loss else None,
                      "max_drawdown_trade_sequence_usd":round(dd,2),
                      "buy_trades":int((g.side=="BUY").sum()),"sell_trades":int((g.side=="SELL").sum()),
                      "tp":int((g.exit_reason=="TP").sum()),"sl":int((g.exit_reason=="SL").sum()),
                      "time_exit":int((g.exit_reason=="TIME").sum())})
summary = {"source":"Dukascopy XAUUSD M1 bid+ask","period":"2020-01-01 through 2025-12-31",
           "timezone":"America/New_York","execution":"ask buy entry / bid buy exit; bid sell entry / ask sell exit",
           "assumptions":{"lot":0.01,"contract_oz_per_lot":100,"tp_price_move":10,"sl_price_move":10,
                          "slippage_price_per_side":SLIP,"commission":"not included; broker-specific commission unavailable",
                          "intrabar_tie":"stop first","time_exit":"15:59 NY close"},
           "data":{"bid_file":BID.name,"ask_file":ASK.name,"joined_m1_rows":len(x),"complete_signal_sessions":len(sig)},
           "results":summaries}
(OUT / "summary.json").write_text(json.dumps(summary, indent=2))
print(json.dumps(summary, indent=2))

# Backtest execution trigger: isolated PAP research branch.
