package dev.rogler.teamwars.neoforge.voice;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Discovered by Simple Voice Chat when installed; never linked by Core on startup. */
@ForgeVoicechatPlugin
public final class TeamRadioPlugin implements VoicechatPlugin {
    @Override public String getPluginId() { return "rogler_team_radio"; }

    @Override public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, event -> TeamRadio.voiceReady(true));
        registration.registerEvent(VoicechatServerStoppedEvent.class, event -> TeamRadio.voiceReady(false));
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophone);
    }

    private void onMicrophone(MicrophonePacketEvent event) {
        var connection = event.getSenderConnection();
        if (connection == null || !event.getPacket().isWhispering() || event.isCancelled()) return;
        UUID sender = connection.getPlayer().getUuid();
        if (!TeamRadio.selected(sender) || !event.cancel()) return;

        var packet = event.getPacket().staticSoundPacketBuilder();
        var voice = event.getVoicechat();
        TeamRadio.route(sender, (party, recipients) -> {
            UUID channel = UUID.nameUUIDFromBytes(("rogler-radio:" + party + ":" + sender)
                .getBytes(StandardCharsets.UTF_8));
            var sound = packet.channelId(channel).build();
            for (UUID id : recipients) {
                if (sender.equals(id)) continue;
                var recipient = voice.getConnectionOf(id);
                if (recipient != null && recipient.isInstalled() && recipient.isConnected() && !recipient.isDisabled())
                    voice.sendStaticSoundPacketTo(recipient, sound);
            }
        });
    }
}
