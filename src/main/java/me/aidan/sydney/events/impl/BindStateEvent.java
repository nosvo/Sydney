package me.aidan.sydney.events.impl;

import lombok.AllArgsConstructor;
import lombok.Getter;
import me.aidan.sydney.events.Event;

@Getter
@AllArgsConstructor
public class BindStateEvent extends Event {
    private final int key;
    private final boolean pressed;
}
