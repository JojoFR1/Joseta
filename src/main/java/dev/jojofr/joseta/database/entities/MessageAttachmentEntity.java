package dev.jojofr.joseta.database.entities;

import net.dv8tion.jda.api.entities.Message;

public record MessageAttachmentEntity(
    long id,
    
    long messageId,
    String filename,
    String extension,
    String description,
    String contentType,
    String url,
    String proxyUrl,
    int size,
    int width,
    int height
) {
    public static MessageAttachmentEntity create(long messageId, Message.Attachment attachment) {
        return new MessageAttachmentEntity(
            attachment.getIdLong(),
            messageId,
            attachment.getFileName(),
            attachment.getFileExtension(),
            attachment.getDescription(),
            attachment.getContentType(),
            attachment.getUrl(),
            attachment.getProxyUrl(),
            attachment.getSize(),
            attachment.getWidth(),
            attachment.getHeight()
        );
    }
}