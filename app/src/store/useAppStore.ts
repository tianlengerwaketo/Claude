import AsyncStorage from '@react-native-async-storage/async-storage';
import { create } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';
import { EMOJI_PALETTE } from '../constants/emoji';
import type { DetectedPerson, UserProfile } from '../types';
import { generateDeviceToken } from '../utils/token';

type DetectedPersonUpdate = Omit<DetectedPerson, 'firstDetectedAt' | 'remoteOfflineSince'>;

interface AppState {
  /** This install's own BLE broadcast token / Firestore presence+chat id. Generated once, persisted forever. */
  deviceToken: string;
  profile: UserProfile;
  isDetectable: boolean;
  isSearching: boolean;
  isBluetoothOn: boolean;
  hasHydrated: boolean;
  /** Everyone ever detected - a persistent log, not a live-only radar. */
  detectedPeople: Record<string, DetectedPerson>;
  /** conversationId -> timestamp (ms) this device last had that chat open, for the unread badge in "Mensajes". */
  conversationsLastReadAt: Record<string, number>;

  setProfile: (profile: UserProfile) => void;
  setDetectable: (value: boolean) => void;
  setSearching: (value: boolean) => void;
  setBluetoothOn: (value: boolean) => void;
  upsertDetectedPerson: (person: DetectedPersonUpdate) => void;
  setRemoteOfflineSince: (token: string, value: number | null) => void;
  removeDetectedPerson: (token: string) => void;
  clearDetectedPeople: () => void;
  markConversationRead: (conversationId: string) => void;
}

export const useAppStore = create<AppState>()(
  persist(
    (set) => ({
      deviceToken: generateDeviceToken(),
      profile: { name: '', emoji: EMOJI_PALETTE[0], phone: '' },
      isDetectable: false,
      isSearching: false,
      isBluetoothOn: false,
      hasHydrated: false,
      detectedPeople: {},
      conversationsLastReadAt: {},

      setProfile: (profile) => set({ profile }),
      setDetectable: (value) => set({ isDetectable: value }),
      setSearching: (value) => set({ isSearching: value }),
      setBluetoothOn: (value) => set({ isBluetoothOn: value }),

      upsertDetectedPerson: (person) =>
        set((state) => {
          const existing = state.detectedPeople[person.token];
          return {
            detectedPeople: {
              ...state.detectedPeople,
              [person.token]: {
                ...person,
                firstDetectedAt: existing?.firstDetectedAt ?? person.detectedAt,
                // A live BLE advert is proof they're on right now, whatever
                // the last Firestore presence check said.
                remoteOfflineSince: null,
              },
            },
          };
        }),

      setRemoteOfflineSince: (token, value) =>
        set((state) => {
          const existing = state.detectedPeople[token];
          if (!existing) return state;
          return { detectedPeople: { ...state.detectedPeople, [token]: { ...existing, remoteOfflineSince: value } } };
        }),

      removeDetectedPerson: (token) =>
        set((state) => {
          const next = { ...state.detectedPeople };
          delete next[token];
          return { detectedPeople: next };
        }),

      clearDetectedPeople: () => set({ detectedPeople: {} }),

      markConversationRead: (conversationId) =>
        set((state) => ({
          conversationsLastReadAt: { ...state.conversationsLastReadAt, [conversationId]: Date.now() },
        })),
    }),
    {
      name: 'person-detection-profile',
      storage: createJSONStorage(() => AsyncStorage),
      // The device token, profile and detection history are worth
      // remembering across launches; live toggle/search state should
      // always start fresh.
      partialize: (state) => ({
        deviceToken: state.deviceToken,
        profile: state.profile,
        detectedPeople: state.detectedPeople,
        conversationsLastReadAt: state.conversationsLastReadAt,
      }),
      onRehydrateStorage: () => () => useAppStore.setState({ hasHydrated: true }),
    }
  )
);
