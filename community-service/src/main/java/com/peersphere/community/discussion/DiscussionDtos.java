package com.peersphere.community.discussion;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class DiscussionDtos {

    private DiscussionDtos() {
    }

    /** type defaults to DISCUSSION. ANNOUNCEMENT is for the owner and moderators. */
    public record CreatePostRequest(
            PostType type,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 10000) String body) {
    }

    public record CreateCommentRequest(@NotBlank @Size(max = 5000) String body) {
    }

    public record PostSummary(UUID id, UUID communityId, UUID authorId, PostType type, String title,
                              int commentCount, Instant createdAt, Instant lastActivityAt) {
        static PostSummary from(Post p) {
            return new PostSummary(p.getId(), p.getCommunityId(), p.getAuthorId(), p.getType(), p.getTitle(),
                    p.getCommentCount(), p.getCreatedAt(), p.getLastActivityAt());
        }
    }

    public record CommentResponse(UUID id, UUID authorId, String body, Instant createdAt) {
        static CommentResponse from(Comment c) {
            return new CommentResponse(c.getId(), c.getAuthorId(), c.getBody(), c.getCreatedAt());
        }
    }

    public record PostDetail(PostSummary post, String body, List<CommentResponse> comments) {
    }
}
