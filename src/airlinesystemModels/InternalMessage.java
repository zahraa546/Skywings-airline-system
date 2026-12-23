package airlinesystemModels;

import java.sql.Timestamp;

public class InternalMessage {
    private int messageId;
    private int senderUserId;
    private String senderName;
    private String senderRole;
    private String messageText;
    private Timestamp sentAt;

    public InternalMessage() {}

    public InternalMessage(int messageId, int senderUserId, String senderName, String senderRole,
                            String messageText, Timestamp sentAt) {
        this.messageId = messageId;
        this.senderUserId = senderUserId;
        this.senderName = senderName;
        this.senderRole = senderRole;
        this.messageText = messageText;
        this.sentAt = sentAt;
    }

    public int getMessageId() { return messageId; }
    public void setMessageId(int messageId) { this.messageId = messageId; }

    public int getSenderUserId() { return senderUserId; }
    public void setSenderUserId(int senderUserId) { this.senderUserId = senderUserId; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public String getSenderRole() { return senderRole; }
    public void setSenderRole(String senderRole) { this.senderRole = senderRole; }

    public String getMessageText() { return messageText; }
    public void setMessageText(String messageText) { this.messageText = messageText; }

    public Timestamp getSentAt() { return sentAt; }
    public void setSentAt(Timestamp sentAt) { this.sentAt = sentAt; }
}
