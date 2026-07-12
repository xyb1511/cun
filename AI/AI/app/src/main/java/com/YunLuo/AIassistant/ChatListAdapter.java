package com.YunLuo.AIassistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.List;

public class ChatListAdapter extends BaseAdapter {
    private Context context;
    private List<Message> messages;
    private SharedPreferences prefs;
    private int userAvatarRes;
    private int aiAvatarRes;

    public ChatListAdapter(Context context, List<Message> messages) {
        this.context = context;
        this.messages = messages;
        prefs = context.getSharedPreferences("AIChatPrefs", Context.MODE_PRIVATE);
        loadAvatarResources();
    }

    private void loadAvatarResources() {
        // 用户头像
        String userAvatarName = prefs.getString("user_avatar", "ic_default_user");
        userAvatarRes = context.getResources().getIdentifier(userAvatarName, "drawable", context.getPackageName());
        if (userAvatarRes == 0) userAvatarRes = R.drawable.ic_default_user;

        // AI头像
        String aiAvatarName = prefs.getString("ai_avatar", "ic_default_ai");
        aiAvatarRes = context.getResources().getIdentifier(aiAvatarName, "drawable", context.getPackageName());
        if (aiAvatarRes == 0) aiAvatarRes = R.drawable.ic_default_ai;
    }

    public void refreshAvatars() {
        loadAvatarResources();
        notifyDataSetChanged();
    }

    @Override
    public int getCount() { return messages.size(); }

    @Override
    public Object getItem(int position) { return messages.get(position); }

    @Override
    public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Message msg = messages.get(position);
        int layoutRes = msg.getRole().equals("user") ? R.layout.item_message_user : R.layout.item_message_bot;
        if (convertView == null || (convertView.getTag() != null && (Integer)convertView.getTag() != layoutRes)) {
            convertView = LayoutInflater.from(context).inflate(layoutRes, parent, false);
            convertView.setTag(layoutRes);
        }
        TextView textView = convertView.findViewById(R.id.messageText);
        textView.setText(msg.getContent());

        // 设置头像
        ImageView avatar = convertView.findViewById(msg.getRole().equals("user") ? R.id.userAvatar : R.id.aiAvatar);
        if (avatar != null) {
            avatar.setImageResource(msg.getRole().equals("user") ? userAvatarRes : aiAvatarRes);
        }
        return convertView;
    }
}