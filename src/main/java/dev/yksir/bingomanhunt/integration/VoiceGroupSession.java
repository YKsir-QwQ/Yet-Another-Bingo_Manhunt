package dev.yksir.bingomanhunt.integration;

import de.maxhenkel.voicechat.api.*;
import java.util.*;

/** Owns only the temporary groups created for one Bingo round. */
public final class VoiceGroupSession {
    private final VoicechatServerApi api;
    private final Map<String, Group> groups = new HashMap<>();
    private final Map<UUID, Group> previous = new HashMap<>();
    private final Map<UUID, String> assigned = new HashMap<>();
    public VoiceGroupSession(VoicechatServerApi api) { this.api = api; }
    public synchronized void reconnect(UUID player) { assigned.remove(player); }
    public synchronized void sync(Map<String, String> names, Map<UUID, String> members) {
        for (var entry : members.entrySet()) {
            UUID player = entry.getKey(); String team = entry.getValue();
            VoicechatConnection connection = api.getConnectionOf(player);
            if (connection == null || !connection.isConnected()) continue;
            if (team.equals(assigned.get(player))) continue;
            Group group = groups.get(team);
            if (group == null || api.getGroup(group.getId()) == null) {
                group = api.groupBuilder().setName(names.getOrDefault(team, team)).setPassword(UUID.randomUUID().toString())
                        .setPersistent(false).setHidden(true).setType(Group.Type.NORMAL).build();
                if (group == null) continue;
                groups.put(team, group);
            }
            if (!previous.containsKey(player)) previous.put(player, connection.getGroup());
            connection.setGroup(group); assigned.put(player, team);
        }
    }
    public synchronized void end() {
        Set<UUID> owned = new HashSet<>(); for (Group group : groups.values()) owned.add(group.getId());
        for (var entry : previous.entrySet()) {
            VoicechatConnection connection = api.getConnectionOf(entry.getKey());
            if (connection != null && connection.getGroup() != null && owned.contains(connection.getGroup().getId()))
                connection.setGroup(entry.getValue() == null ? null : api.getGroup(entry.getValue().getId()));
        }
        for (UUID id : owned) api.removeGroup(id);
        groups.clear(); previous.clear(); assigned.clear();
    }
}
