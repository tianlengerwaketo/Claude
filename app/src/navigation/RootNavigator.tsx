import { NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator, type NativeStackNavigationProp } from '@react-navigation/native-stack';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useConversations } from '../hooks/useConversations';
import { ChatScreen } from '../screens/ChatScreen';
import { HomeScreen } from '../screens/HomeScreen';
import { MessagesScreen } from '../screens/MessagesScreen';
import { ProfileScreen } from '../screens/ProfileScreen';

export type RootStackParamList = {
  Home: undefined;
  Profile: undefined;
  Messages: undefined;
  Chat: { token: string; name: string; emoji: string };
};

const Stack = createNativeStackNavigator<RootStackParamList>();

function HomeHeaderRight({ navigation }: { navigation: NativeStackNavigationProp<RootStackParamList, 'Home'> }) {
  const conversations = useConversations();
  const hasUnread = conversations.some((conversation) => conversation.isUnread);

  return (
    <View style={styles.headerRight}>
      <Pressable onPress={() => navigation.navigate('Messages')} hitSlop={12} style={styles.headerButton}>
        <Text style={styles.headerButtonText}>💬 Mensajes</Text>
        {hasUnread && <View style={styles.unreadDot} />}
      </Pressable>
      <Pressable onPress={() => navigation.navigate('Profile')} hitSlop={12}>
        <Text style={styles.headerButtonText}>Perfil</Text>
      </Pressable>
    </View>
  );
}

export function RootNavigator() {
  return (
    <NavigationContainer>
      <Stack.Navigator>
        <Stack.Screen
          name="Home"
          component={HomeScreen}
          options={({ navigation }) => ({
            title: 'Gente cerca',
            headerRight: () => <HomeHeaderRight navigation={navigation} />,
          })}
        />
        <Stack.Screen name="Profile" component={ProfileScreen} options={{ title: 'Tu perfil' }} />
        <Stack.Screen name="Messages" component={MessagesScreen} options={{ title: 'Mensajes' }} />
        <Stack.Screen
          name="Chat"
          component={ChatScreen}
          options={({ route }) => ({ title: `${route.params.emoji} ${route.params.name}` })}
        />
      </Stack.Navigator>
    </NavigationContainer>
  );
}

const styles = StyleSheet.create({
  headerRight: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 16,
  },
  headerButton: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
  },
  headerButtonText: {
    fontSize: 15,
    fontWeight: '600',
    color: '#2563eb',
  },
  unreadDot: {
    width: 8,
    height: 8,
    borderRadius: 4,
    backgroundColor: '#dc2626',
  },
});
