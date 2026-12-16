.SUFFIXES:

ifeq ($(strip $(DEVKITARM)),)
$(error "Please set DEVKITARM in your environment")
endif
ifeq ($(strip $(DEVKITPRO)),)
$(error "Please set DEVKITPRO in your environment")
endif

TOPDIR := $(CURDIR)
include $(DEVKITARM)/3ds_rules

TARGET := NewLeafProbe
PLGINFO := NewLeafProbe.plgInfo
BUILD := build
INCLUDES := Includes
LIBDIRS := $(DEVKITPRO)/libctru
SOURCES := Sources
ARCH := -march=armv6k -mlittle-endian -mtune=mpcore -mfloat-abi=hard
CFLAGS := -Os -mword-relocations -Wall -Wextra -Wno-main -fomit-frame-pointer -ffunction-sections -fno-strict-aliasing $(ARCH) -D__3DS__
CXXFLAGS := $(CFLAGS) -fno-rtti -fno-exceptions -std=gnu++11
ASFLAGS := $(ARCH)
LDFLAGS := -T $(TOPDIR)/3ds.ld $(ARCH) -Os -Wl,--gc-sections
LIBS := -lctru

ifneq ($(BUILD),$(notdir $(CURDIR)))
export OUTPUT := $(CURDIR)/$(TARGET)
export TOPDIR := $(CURDIR)
export VPATH := $(foreach dir,$(SOURCES),$(CURDIR)/$(dir))
export DEPSDIR := $(CURDIR)/$(BUILD)
CFILES := $(foreach dir,$(SOURCES),$(notdir $(wildcard $(dir)/*.c)))
SFILES := $(foreach dir,$(SOURCES),$(notdir $(wildcard $(dir)/*.s)))
export LD := $(CC)
export OFILES := $(CFILES:.c=.o) $(SFILES:.s=.o)
export INCLUDE := $(foreach dir,$(INCLUDES),-I $(CURDIR)/$(dir)) $(foreach dir,$(LIBDIRS),-I $(dir)/include) -I $(CURDIR)/$(BUILD)
export LIBPATHS := $(foreach dir,$(LIBDIRS),-L $(dir)/lib)
.PHONY: all clean
all: $(BUILD)
$(BUILD):
	@mkdir -p $@
	@$(MAKE) --no-print-directory -C $(BUILD) -f $(CURDIR)/Makefile
clean:
	@rm -rf $(BUILD) $(OUTPUT).3gx $(OUTPUT).elf
else
DEPENDS := $(OFILES:.o=.d)
$(OUTPUT).3gx: $(OFILES)
%.3gx: %.elf
	@3gxtool -s $(word 1,$^) $(TOPDIR)/$(PLGINFO) $@
.PRECIOUS: %.elf
-include $(DEPENDS)
endif
