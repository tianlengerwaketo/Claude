import { FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useConversations, type ConversationSummary } from '../hooks/useConversations';
import { formatDetectedAt } from '../utils/time';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import type { RootStackParamList } from '../navigation/RootNavigator';

type Props = NativeStackScreenProps<RootStackParamList, 'Messages'>;

function previewText(conversation: ConversationSummary): string {
  const { lastMessage } = conversation;
  if (!lastMessage) return 'Todavía no hay mensajes.';
  if (lastMessage.type === 'phone_share') return '📞 Compartió un WhatsApp';
  return lastMessage.text;
}

export function MessagesScreen({ navigation }: Props) {
  const conversations = useConversations();

  return (
    <SafeAreaView style={styles.screen} edges={['bottom', 'left', 'right']}>
      {conversations.length === 0 ? (
        <View style={styles.emptyState}>
          <Text style={styles.emptyText}>Todavía no tenés conversaciones.</Text>
          <Text style={styles.emptyHint}>
            Cuando detectes a alguien y le escribas, o alguien te escriba a vos, la conversación va a aparecer acá -
            aunque ya no estén cerca por Bluetooth.
          </Text>
        </View>
      ) : (
        <FlatList
          data={conversations}
          keyExtractor={(item) => item.conversationId}
          contentContainerStyle={styles.list}
          renderItem={({ item }) => (
            <Pressable
              style={styles.row}
              onPress={() => navigation.navigate('Chat', { token: item.token, name: item.name, emoji: item.emoji })}
            >
              <Text style={styles.emoji}>{item.emoji}</Text>
              <View style={styles.info}>
                <View style={styles.topLine}>
                  <Text style={styles.name}>{item.name}</Text>
                  {item.lastMessage && (
                    <Text style={styles.timestamp}>{formatDetectedAt(item.lastMessage.createdAt)}</Text>
                  )}
                </View>
                <Text style={[styles.preview, item.isUnread && styles.previewUnread]} numberOfLines={1}>
                  {previewText(item)}
                </Text>
              </View>
              {item.isUnread && <View style={styles.unreadDot} />}
            </Pressable>
          )}
        />
      )}
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: '#f3f4f6',
  },
  list: {
    padding: 16,
    gap: 10,
  },
  emptyState: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    paddingHorizontal: 24,
  },
  emptyText: {
    fontSize: 15,
    fontWeight: '600',
    color: '#374151',
    textAlign: 'center',
  },
  emptyHint: {
    fontSize: 13,
    color: '#9ca3af',
    textAlign: 'center',
  },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    backgroundColor: '#ffffff',
    borderRadius: 14,
    padding: 14,
  },
  emoji: {
    fontSize: 28,
  },
  info: {
    flex: 1,
    gap: 2,
  },
  topLine: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: 8,
  },
  name: {
    fontSize: 15,
    fontWeight: '600',
    color: '#111827',
  },
  timestamp: {
    fontSize: 11,
    color: '#9ca3af',
  },
  preview: {
    fontSize: 13,
    color: '#6b7280',
  },
  previewUnread: {
    color: '#111827',
    fontWeight: '700',
  },
  unreadDot: {
    width: 10,
    height: 10,
    borderRadius: 5,
    backgroundColor: '#2563eb',
  },
});
