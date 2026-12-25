/* Xvfb's accepted TCP switch has no bind-address option. Restrict its process
 * to host loopback. Never starts a listener, changes host rules or grants AF_UNIX. */
#include <sys/socket.h>
#include <sys/syscall.h>
#include <unistd.h>
#include <netinet/in.h>
#include <errno.h>
int bind(int fd,const struct sockaddr* address,socklen_t n) {
    if(!address){errno=EINVAL;return -1;}
    if(address->sa_family==AF_INET&&n==sizeof(struct sockaddr_in)){
        struct sockaddr_in safe=*(const struct sockaddr_in*)address;
        safe.sin_addr.s_addr=htonl(INADDR_LOOPBACK);
        return syscall(SYS_bind,fd,&safe,sizeof safe);
    }
    if(address->sa_family==AF_INET6&&n==sizeof(struct sockaddr_in6)){
        struct sockaddr_in6 safe=*(const struct sockaddr_in6*)address;
        safe.sin6_addr=in6addr_loopback;
        return syscall(SYS_bind,fd,&safe,sizeof safe);
    }
    errno=EACCES;return -1;
}
