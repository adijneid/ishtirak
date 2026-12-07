package org.example.ishtirak.server.user;

import io.grpc.stub.StreamObserver;
import org.example.ishtirak.common.user.UserResponse;
import org.example.ishtirak.grpc.user.ListUsersReply;
import org.example.ishtirak.grpc.user.ListUsersRequest;
import org.example.ishtirak.grpc.user.UserItem;
import org.example.ishtirak.grpc.user.UserServiceGrpc;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * gRPC endpoint for listing the user accounts (user.proto). It calls the same UserService as
 * UserController and, like GET /api/users, is reserved for the administrator.
 */
@GrpcService
@PreAuthorize("hasRole('ADMIN')")
public class UserGrpcService extends UserServiceGrpc.UserServiceImplBase {
    private final UserService userService;

    /**
     * Creates the gRPC service.
     *
     * @param userService business rules for user accounts
     */
    public UserGrpcService(UserService userService) {
        this.userService = userService;
    }

    /**
     * Unary ListUsers: all user accounts.
     *
     * @param request          the empty request message
     * @param responseObserver receives the single reply, then the completion signal
     */
    @Override
    public void listUsers(ListUsersRequest request, StreamObserver<ListUsersReply> responseObserver) {
        ListUsersReply.Builder reply = ListUsersReply.newBuilder();
        for (UserResponse user : userService.findAll()) {
            reply.addUsers(UserItem.newBuilder()
                    .setId(user.id())
                    .setUsername(user.username())
                    .setFullName(user.fullName())
                    .setRole(user.role().name())
                    .setActive(user.active()));
        }
        responseObserver.onNext(reply.build());
        responseObserver.onCompleted();
    }
}
