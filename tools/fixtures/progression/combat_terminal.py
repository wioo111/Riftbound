"""Resolve a sparsely-polled combat terminal state without inventing a kill."""
import re

def observed_caused_death(fresh_log, boss_name):
    if not boss_name:
        return False
    # Only compare native server records after this fight's known start. A
    # client chat replay, setup suicide, other victim or other boss cannot win.
    line = (r"^\[[^\n]+\] \[Server thread/INFO\] \[minecraft/MinecraftServer\]: "
            r"Dev (?:was slain by|was shot by|was killed by|was pummeled by|was fireballed by) "
            + re.escape(boss_name) + r"\.?\s*$")
    return bool(re.search(line, fresh_log, re.M))

def disappearance_result(probe, prefix, start_tick, fresh_log_offset, boss_name):
    """Give late scoreboard events three distinct server-tick observations."""
    last = -1
    sampled = []
    for _ in range(6):
        tick = probe.result(prefix + "time query gametime")
        if tick <= last or tick < start_tick:
            continue
        last = tick
        deaths = probe.result("scoreboard players get Dev bdeath")
        kills = probe.result("scoreboard players get Dev bkill")
        sampled.append((tick, deaths, kills))
        seen = observed_caused_death(probe._text()[fresh_log_offset:], boss_name)
        if kills > 0 and (deaths > 0 or seen):
            return "mutual_or_ambiguous", f"Cannot decide from paired death/kill samples {sampled}."
        if seen:
            return "player_death", f"Native same-fight death event matches Dev and {boss_name}; score samples {sampled}."
        if len(sampled) == 3:
            break
    if len(sampled) < 3:
        return "invalid_watchdog", f"Fewer than three distinct server ticks near root absence: {sampled}."
    if all(deaths == 0 for _, deaths, _ in sampled) and all(kills > 0 for _, _, kills in sampled):
        return "victory", f"Credited current-boss kill across samples {sampled}."
    if any(deaths > 0 for _, deaths, _ in sampled):
        return "death_unattributed", f"Current death score rose without a matching native {boss_name} death line: {sampled}."
    return "root_absent", f"No credited kill or matching death over samples {sampled}."
