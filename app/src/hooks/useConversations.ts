import { useEffect, useState } from 'react';
import { subscribeConversationsForToken, subscribeLastMessage } from '../services/chatService';
import { subscribePresence } from '../services/presenceService';
import { useAppStore } from '../store/useAppStore';
import type { ChatMessage, Conversation } from '../types';

export interface ConversationSummary {
  conversationId: string;
  token: string;
  name: string;
  emoji: string;
  lastMessage: ChatMessage | null;
  isUnread: boolean;
}

/**
 * All of this device's conversations, each enriched with the other side's
 * current name/emoji and last message, sorted most-recent-first. This is
 * what makes an incoming chat visible to someone even if they never
 * BLE-detected the sender themselves - the pairing lives in Firestore, not
 * in the local detectedPeople list.
 */
export function useConversations(): ConversationSummary[] {
  const deviceToken = useAppStore((state) => state.deviceToken);
  const hasHydrated = useAppStore((state) => state.hasHydrated);
  const conversationsLastReadAt = useAppStore((state) => state.conversationsLastReadAt);

  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [details, setDetails] = useState<Record<string, { name: string; emoji: string; lastMessage: ChatMessage | null }>>(
    {}
  );

  useEffect(() => {
    if (!hasHydrated) return;
    return subscribeConversationsForToken(deviceToken, setConversations);
  }, [hasHydrated, deviceToken]);

  useEffect(() => {
    const unsubscribes = conversations.map((conversation) => {
      const unsubPresence = subscribePresence(conversation.otherToken, (presence) => {
        setDetails((prev) => ({
          ...prev,
          [conversation.id]: {
            name: presence?.name ?? prev[conversation.id]?.name ?? 'Alguien',
            emoji: presence?.emoji ?? prev[conversation.id]?.emoji ?? '🙂',
            lastMessage: prev[conversation.id]?.lastMessage ?? null,
          },
        }));
      });
      const unsubLastMessage = subscribeLastMessage(conversation.id, (lastMessage) => {
        setDetails((prev) => ({
          ...prev,
          [conversation.id]: {
            name: prev[conversation.id]?.name ?? 'Alguien',
            emoji: prev[conversation.id]?.emoji ?? '🙂',
            lastMessage,
          },
        }));
      });
      return () => {
        unsubPresence();
        unsubLastMessage();
      };
    });

    return () => unsubscribes.forEach((unsubscribe) => unsubscribe());
  }, [conversations]);

  return conversations
    .map((conversation) => {
      const detail = details[conversation.id];
      const lastMessage = detail?.lastMessage ?? null;
      const lastReadAt = conversationsLastReadAt[conversation.id] ?? 0;
      return {
        conversationId: conversation.id,
        token: conversation.otherToken,
        name: detail?.name ?? 'Alguien',
        emoji: detail?.emoji ?? '🙂',
        lastMessage,
        isUnread: Boolean(lastMessage && lastMessage.senderToken !== deviceToken && lastMessage.createdAt > lastReadAt),
      };
    })
    .sort((a, b) => (b.lastMessage?.createdAt ?? 0) - (a.lastMessage?.createdAt ?? 0));
}
