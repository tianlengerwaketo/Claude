import {
  addDoc,
  collection,
  doc,
  limit,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  onSnapshot,
  where,
} from 'firebase/firestore';
import { db } from './firebase';
import { getPresence } from './presenceService';
import type { ChatMessage, ChatMessageType, Conversation } from '../types';

/** Deterministic id so both sides land on the same conversation without a lookup step. */
export function conversationIdFor(tokenA: string, tokenB: string): string {
  return [tokenA, tokenB].sort().join('_');
}

export class RecipientNotDetectableError extends Error {
  constructor() {
    super('La otra persona ya no tiene "Quiero ser detectado" activado, no le podés escribir ahora.');
  }
}

export async function sendMessage(
  conversationId: string,
  participants: [string, string],
  senderToken: string,
  text: string,
  type: ChatMessageType = 'text'
): Promise<void> {
  const recipientToken = participants.find((token) => token !== senderToken)!;

  // Enforced again server-side by firestore.rules - this client-side check
  // just gives an immediate, friendly error instead of a silent rule denial.
  const recipientPresence = await getPresence(recipientToken);
  if (!recipientPresence?.isDetectable) throw new RecipientNotDetectableError();

  await setDoc(doc(db, 'conversations', conversationId), { participants }, { merge: true });
  await addDoc(collection(db, 'conversations', conversationId, 'messages'), {
    senderToken,
    type,
    text,
    createdAt: serverTimestamp(),
  });
}

function messageFromSnapshot(docSnapshot: { id: string; data: () => any }): ChatMessage {
  const data = docSnapshot.data();
  return {
    id: docSnapshot.id,
    senderToken: data.senderToken,
    type: data.type ?? 'text',
    text: data.text ?? '',
    createdAt: data.createdAt?.toMillis?.() ?? Date.now(),
  };
}

export function subscribeMessages(conversationId: string, callback: (messages: ChatMessage[]) => void): () => void {
  const messagesQuery = query(collection(db, 'conversations', conversationId, 'messages'), orderBy('createdAt', 'asc'));

  return onSnapshot(messagesQuery, (snapshot) => {
    callback(snapshot.docs.map(messageFromSnapshot));
  });
}

/** Live "most recent message" for a conversation preview row - avoids downloading full history just to show one line. */
export function subscribeLastMessage(conversationId: string, callback: (message: ChatMessage | null) => void): () => void {
  const lastMessageQuery = query(
    collection(db, 'conversations', conversationId, 'messages'),
    orderBy('createdAt', 'desc'),
    limit(1)
  );

  return onSnapshot(lastMessageQuery, (snapshot) => {
    callback(snapshot.docs[0] ? messageFromSnapshot(snapshot.docs[0]) : null);
  });
}

/**
 * All conversations this device is a participant in, regardless of whether
 * it ever BLE-detected the other side - this is what lets someone see a
 * message sent to them by a person they never scanned themselves (e.g. only
 * the sender had "buscar gente" on).
 */
export function subscribeConversationsForToken(
  myToken: string,
  callback: (conversations: Conversation[]) => void
): () => void {
  const conversationsQuery = query(collection(db, 'conversations'), where('participants', 'array-contains', myToken));

  return onSnapshot(conversationsQuery, (snapshot) => {
    const conversations = snapshot.docs.map((docSnapshot) => {
      const participants = docSnapshot.data().participants as [string, string];
      return {
        id: docSnapshot.id,
        otherToken: participants.find((token) => token !== myToken) ?? participants[0],
      };
    });
    callback(conversations);
  });
}
