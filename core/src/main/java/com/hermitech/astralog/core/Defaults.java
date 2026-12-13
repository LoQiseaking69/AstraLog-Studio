package com.hermitech.astralog.core;

import java.util.ArrayList;
import java.util.List;

/** Starter agents, so the studio is useful before anything is designed. */
public final class Defaults {
    private Defaults() {}

    public static List<Agent> starterAgents() {
        List<Agent> out = new ArrayList<Agent>();
        out.add(astra());
        out.add(focus());
        return out;
    }

    /** Astra: a voice journal and everyday helper. */
    public static Agent astra() {
        Agent a = new Agent();
        a.name = "Astra";
        a.persona = "A calm voice journal. Keeps a log of what you say and answers quick questions, all on the phone.";
        a.greeting = "Astra here. Tell me what to log, or ask me something.";
        a.fallback = "I didn't catch that. Say \"log\" and then what happened, or ask what I can do.";
        a.color = 0x7C5CFF;
        a.skills.add(new Skill("Log an entry", Action.LOG)
                .trigger("log {text}", "note {text}", "remember that {text}", "write down {text}", "add to the log {text}")
                .respond("Logged.", "Got it, that's in the log.", "Saved. That makes {count} entries."));
        a.skills.add(new Skill("Read today's log", Action.RECALL)
                .trigger("what did i log today", "read my log", "read today's log", "what's in the log", "recap today")
                .respond("Here's today. {entries}"));
        a.skills.add(new Skill("Log summary", Action.LOG_STATUS)
                .trigger("how many entries", "log status", "what was my last entry")
                .respond("The log has {count} entries. The latest: {latest}."));
        a.skills.add(new Skill("Time", Action.TIME)
                .trigger("what time is it", "what's the time", "tell me the time", "time check")
                .respond("It's {time}."));
        a.skills.add(new Skill("Date", Action.DATE)
                .trigger("what's the date", "what day is it", "what's today", "today's date")
                .respond("Today is {date}."));
        a.skills.add(new Skill("Calculate", Action.MATH)
                .trigger("what is {expr}", "what's {expr}", "calculate {expr}", "work out {expr}")
                .respond("That's {result}.", "{result}."));
        a.skills.add(new Skill("Timer", Action.TIMER)
                .trigger("set a timer for {amount:number} {unit}", "timer for {amount:number} {unit}",
                        "{amount:number} {unit} timer", "remind me in {amount:number} {unit}")
                .respond("Timer set for {duration}.", "Okay, {duration}. I'll tell you when it's done."));
        a.skills.add(new Skill("Repeat", Action.REPEAT).trigger("say that again", "repeat that", "come again", "pardon"));
        a.skills.add(new Skill("Help", Action.HELP)
                .trigger("what can you do", "help", "list your skills")
                .respond("I can {skills}."));
        a.skills.add(new Skill("Greeting", Action.SAY)
                .trigger("hello", "hi", "hey astra", "good morning", "good evening")
                .respond("Hello. Ready when you are.", "Hi. What's on your mind?"));
        a.skills.add(new Skill("Thanks", Action.SAY)
                .trigger("thank you", "thanks", "cheers")
                .respond("Any time.", "You're welcome."));
        a.skills.add(new Skill("Goodbye", Action.GOODBYE)
                .trigger("goodbye", "bye", "that's all", "stop listening")
                .respond("Goodbye. The log is saved.", "Talk soon."));
        return a;
    }

    /** Focus: a work-session coach built on timers and the log. */
    public static Agent focus() {
        Agent a = new Agent();
        a.name = "Focus";
        a.persona = "A short-spoken work coach. Starts focus sprints and logs what got done.";
        a.greeting = "Focus is ready. Say \"focus for 25 minutes\" or tell me what you finished.";
        a.fallback = "Say \"focus for 25 minutes\", \"break for 5 minutes\", or \"done\" and what you finished.";
        a.color = 0x22C3A6;
        a.skills.add(new Skill("Start a sprint", Action.TIMER)
                .trigger("start a {amount:number} minute sprint", "focus for {amount:number} {unit}",
                        "sprint for {amount:number} {unit}")
                .respond("Sprint on: {duration}. Phone down."));
        a.skills.add(new Skill("Short break", Action.TIMER)
                .trigger("break for {amount:number} {unit}", "take a {amount:number} {unit} break")
                .respond("Break for {duration}. Stand up and stretch."));
        a.skills.add(new Skill("Log a win", Action.LOG)
                .trigger("done {text}", "finished {text}", "shipped {text}", "win {text}")
                .respond("Nice. Logged.", "Logged. Keep going."));
        a.skills.add(new Skill("Today's wins", Action.RECALL)
                .trigger("what did i get done", "today's wins", "recap")
                .respond("Today: {entries}"));
        a.skills.add(new Skill("Help", Action.HELP).trigger("help", "what can you do").respond("I can {skills}."));
        a.skills.add(new Skill("Stop", Action.GOODBYE).trigger("stop", "that's it for today", "goodbye")
                .respond("Good session. See you next time."));
        return a;
    }
}
