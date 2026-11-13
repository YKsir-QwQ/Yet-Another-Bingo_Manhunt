package dev.yksir.bingomanhunt;

import de.maxhenkel.voicechat.api.*;
import dev.yksir.bingomanhunt.integration.VoiceGroupSession;
import java.lang.reflect.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class VoiceGroupSessionTest {
    final Map<UUID, Group> groups = new HashMap<>();
    final Map<UUID, Connection> connections = new HashMap<>();
    final VoicechatServerApi api = proxy(VoicechatServerApi.class, (p, m, a) -> switch (m.getName()) {
        case "getConnectionOf" -> { var c = connections.get(a[0]); yield c == null ? null : proxy(VoicechatConnection.class, (p2, method, args) -> method.invoke(c.api, args)); }
        case "getGroup" -> groups.get(a[0]);
        case "removeGroup" -> groups.remove(a[0]) != null;
        case "groupBuilder" -> builder();
        default -> null;
    });
    Group.Builder builder() {
        Map<String, Object> values = new HashMap<>();
        return proxy(Group.Builder.class, (p, m, a) -> {
            if (m.getName().startsWith("set")) { values.put(m.getName(), a[0]); return p; }
            if (m.getName().equals("build")) {
                UUID id = UUID.randomUUID(); Group group = proxy(Group.class, (g, method, args) -> switch (method.getName()) {
                    case "getId" -> id; case "getName" -> values.get("setName");
                    case "hasPassword" -> values.get("setPassword") != null;
                    case "isPersistent" -> values.get("setPersistent"); case "isHidden" -> values.get("setHidden");
                    case "getType" -> values.get("setType"); default -> null;
                }); groups.put(id, group); return group;
            }
            return null;
        });
    }
    final class Connection {
        Group group; boolean online = true; int changes;
        final VoicechatConnection api = proxy(VoicechatConnection.class, (p, m, a) -> switch (m.getName()) {
            case "getGroup" -> group; case "setGroup" -> { group = (Group) a[0]; changes++; yield null; }
            case "isConnected" -> online; case "isInGroup" -> group != null; default -> null;
        });
    }
    UUID player() { UUID id = UUID.randomUUID(); connections.put(id, new Connection()); return id; }
    @SuppressWarnings("unchecked") static <T> T proxy(Class<T> type, InvocationHandler body) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (p, m, a) -> switch (m.getName()) {
            case "hashCode" -> System.identityHashCode(p); case "equals" -> p == a[0]; case "toString" -> type.getSimpleName();
            default -> body.invoke(p, m, a);
        });
    }
    @Test void activeAndEliminatedTeammatesShareTheirGroupAndOutsideSpectatorsUseAnother() {
        UUID alive = player(), dead = player(), hunter = player(), spectator = player();
        var session = new VoiceGroupSession(api);
        session.sync(Map.of("prey", "猎物", "hunter", "猎人", "spectators", "观战群组"),
                Map.of(alive, "prey", dead, "prey", hunter, "hunter", spectator, "spectators"));
        assertSame(connections.get(alive).group, connections.get(dead).group);
        assertEquals("猎物", connections.get(dead).group.getName()); assertEquals("猎人", connections.get(hunter).group.getName());
        assertEquals("观战群组", connections.get(spectator).group.getName()); assertEquals(3, groups.size());
        assertNotEquals(connections.get(hunter).group.getId(), connections.get(spectator).group.getId());
    }
    @Test void reconnectRejoinsTheExistingTeamGroupWithoutDuplicatingIt() {
        UUID id = player(); var session = new VoiceGroupSession(api);
        session.sync(Map.of("red", "红队"), Map.of(id, "red")); Group group = connections.get(id).group;
        connections.put(id, new Connection()); session.reconnect(id);
        session.sync(Map.of("red", "红队"), Map.of(id, "red"));
        assertSame(group, connections.get(id).group); assertEquals(1, groups.size());
    }
    @Test void freshApiWrappersDoNotRepeatedlyRejoinTheSameGroup() {
        UUID id = player(); var session = new VoiceGroupSession(api);
        session.sync(Map.of("red", "红队"), Map.of(id, "red"));
        session.sync(Map.of("red", "红队"), Map.of(id, "red"));
        assertEquals(1, connections.get(id).changes); assertEquals(1, groups.size());
    }
    @Test void endingTheRoundRemovesOnlyOwnedGroupsAndRestoresExistingVoiceMembership() {
        UUID id = player(); Group old = builder().setName("Existing").setPersistent(true).build(); connections.get(id).group = old;
        var session = new VoiceGroupSession(api); session.sync(Map.of("blue", "蓝队"), Map.of(id, "blue"));
        assertNotSame(old, connections.get(id).group); session.end();
        assertSame(old, connections.get(id).group); assertEquals(Set.of(old.getId()), groups.keySet()); session.end();
        assertEquals(1, groups.size());
    }
    @Test void offlineClientsJoinWhenTheyConnectAndMissingVoiceChatDoesNotAffectCore() {
        UUID id = player(); connections.get(id).online = false; var session = new VoiceGroupSession(api);
        session.sync(Map.of("red", "红队"), Map.of(id, "red")); assertTrue(groups.isEmpty());
        connections.get(id).online = true; session.sync(Map.of("red", "红队"), Map.of(id, "red"));
        assertEquals("红队", connections.get(id).group.getName()); assertDoesNotThrow(ManhuntVoiceChat::tick);
    }
}
