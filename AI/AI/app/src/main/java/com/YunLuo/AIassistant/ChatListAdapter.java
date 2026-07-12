package com.YunLuo.AIassistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
        String userAvatarName = prefs.getString("user_avatar", "ic_default_user");
        userAvatarRes = context.getResources().getIdentifier(userAvatarName, "drawable", context.getPackageName());
        if (userAvatarRes == 0) userAvatarRes = R.drawable.ic_default_user;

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

        // 设置头像
        ImageView avatar = convertView.findViewById(msg.getRole().equals("user") ? R.id.userAvatar : R.id.aiAvatar);
        if (avatar != null) {
            avatar.setImageResource(msg.getRole().equals("user") ? userAvatarRes : aiAvatarRes);
        }

        // 设置消息内容
        TextView textView = convertView.findViewById(R.id.messageText);
        textView.setText(msg.getContent());

        // 处理思考过程（仅 AI 消息）
        if (msg.getRole().equals("assistant")) {
            final LinearLayout thinkingContainer = convertView.findViewById(R.id.thinkingContainer);
            final TextView thinkingText = convertView.findViewById(R.id.thinkingText);
            final TextView thinkingLabel = convertView.findViewById(R.id.thinkingLabel);
            final TextView thinkingToggle = convertView.findViewById(R.id.thinkingToggle);
            final LinearLayout thinkingHeader = convertView.findViewById(R.id.thinkingHeader);

            if (thinkingContainer != null && thinkingText != null && thinkingLabel != null) {
                if (msg.hasThinking()) {
                    thinkingContainer.setVisibility(View.VISIBLE);
                    thinkingText.setText(msg.getThinking());
                    thinkingLabel.setText(context.getString(R.string.thinking_done));

                    // 设置展开/收起切换
                    if (thinkingHeader != null && thinkingToggle != null) {
                        thinkingHeader.setOnClickListener(new View.OnClickListener() {
                            private boolean isExpanded = false;

                            @Override
                            public void onClick(View v) {
                                if (isExpanded) {
                                    thinkingText.setVisibility(View.GONE);
                                    thinkingToggle.setText("▼");
                                    isExpanded = false;
                                } else {
                                    thinkingText.setVisibility(View.VISIBLE);
                                    thinkingToggle.setText("▲");
                                    isExpanded = true;
                                }
                            }
                        });
                    }
                } else {
                    thinkingContainer.setVisibility(View.GONE);
                }
            }
        }

        return convertView;
    }
}