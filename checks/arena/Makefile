TARGET = sprint
OBJS = main.o
CFLAGS = -O2 -G0 -Wall
BUILD_PRX = 1
LIBS = -lpspnet_adhocctl -lpspnet_adhoc -lpspnet -lpsputility
PSP_EBOOT_TITLE = Station Sprint
EXTRA_TARGETS = EBOOT.PBP
PSPSDK = $(shell psp-config --pspsdk-path)
include $(PSPSDK)/lib/build.mak
